package com.agriconnect.marketplace;

import com.agriconnect.auth.dto.RegisterRequest;
import com.agriconnect.payment.entity.EscrowStatus;
import com.agriconnect.payment.entity.EscrowTransaction;
import com.agriconnect.payment.repository.EscrowTransactionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Stock and escrow stay correct through concurrent orders, cancellation and stray payments. */
@SpringBootTest(properties = "app.paystack.secret-key=" + OrderLifecycleIT.SECRET)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderLifecycleIT {

    static final String SECRET = "sk_test_order_lifecycle_secret";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EscrowTransactionRepository escrowRepository;

    private String seller;
    private String buyer;

    @BeforeEach
    void registerBothSides() throws Exception {
        seller = register("OWNER");
        buyer = register("BUYER");
    }

    @Test
    void concurrentOrders_neverOversellTheListing() throws Exception {
        long listing = createListing(10);
        int buyers = 8;
        ExecutorService pool = Executors.newFixedThreadPool(buyers);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < buyers; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return send(orderRequest(listing, 3), buyer).status;
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).filteredOn(s -> s == 201).hasSize(3);
            assertThat(statuses).filteredOn(s -> s == 400).hasSize(5);
        } finally {
            pool.shutdownNow();
        }
        assertThat(listing(listing).get("quantityAvailable").decimalValue()).isEqualByComparingTo("1");
    }

    @Test
    void cancel_returnsStockOnce_andReopensASoldOutListing() throws Exception {
        long listing = createListing(10);
        long order = placeOrder(listing, 10);
        assertThat(listing(listing).get("status").asText()).isEqualTo("SOLD_OUT");

        assertThat(act(order, "cancel", register("BUYER")).status).isEqualTo(403);

        Response cancelled = act(order, "cancel", buyer);
        assertThat(cancelled.status).isEqualTo(200);
        assertThat(cancelled.json.get("status").asText()).isEqualTo("CANCELLED");
        assertThat(act(order, "cancel", buyer).status).isEqualTo(400);

        assertThat(listing(listing).get("status").asText()).isEqualTo("ACTIVE");
        assertThat(listing(listing).get("quantityAvailable").decimalValue()).isEqualByComparingTo("10");
    }

    @Test
    void sellerCanCancelAnUnpaidOrder_andAClosedListingStaysClosed() throws Exception {
        long listing = createListing(10);
        long order = placeOrder(listing, 4);
        assertThat(send(delete("/api/marketplace/listings/" + listing), seller).status).isEqualTo(204);

        assertThat(act(order, "cancel", seller).status).isEqualTo(200);

        assertThat(listing(listing).get("status").asText()).isEqualTo("CLOSED");
        assertThat(listing(listing).get("quantityAvailable").decimalValue()).isEqualByComparingTo("10");
    }

    @Test
    void buyerConfirmsDelivery_onlyAfterFulfilment_andOnlyOnce_evenIfPaidTwice() throws Exception {
        long order = placeOrder(createListing(10), 2);
        EscrowTransaction first = startPayment(order);
        EscrowTransaction second = startPayment(order);
        assertThat(pay(first)).isEqualTo(200);
        assertThat(orderSeenBySeller(order).get("escrowStatus").asText()).isEqualTo("HELD");

        assertThat(act(order, "cancel", buyer).status).isEqualTo(400);
        assertThat(confirmDelivery(order, buyer)).isEqualTo(400);
        assertThat(act(order, "fulfill", seller).status).isEqualTo(200);

        // The buyer completes a second checkout page for the same order.
        assertThat(pay(second)).isEqualTo(200);
        assertThat(orderSeenBySeller(order).get("status").asText()).isEqualTo("FULFILLED");

        // Neither the seller nor an unrelated buyer can release the money.
        assertThat(confirmDelivery(order, seller)).isEqualTo(403);
        assertThat(confirmDelivery(order, register("BUYER"))).isEqualTo(403);
        assertThat(escrowStatus(first)).isEqualTo(EscrowStatus.HELD);

        assertThat(confirmDelivery(order, buyer)).isEqualTo(204);
        assertThat(confirmDelivery(order, buyer)).isEqualTo(400);
        assertThat(escrowStatus(first)).isEqualTo(EscrowStatus.RELEASED);
        assertThat(escrowStatus(second)).isEqualTo(EscrowStatus.HELD);
        assertThat(orderSeenBySeller(order).get("escrowStatus").asText()).isEqualTo("RELEASED");
    }

    @Test
    void paymentArrivingAfterCancellation_isHeldForRefund_andDoesNotReviveTheOrder() throws Exception {
        long order = placeOrder(createListing(10), 2);
        EscrowTransaction payment = startPayment(order);
        assertThat(act(order, "cancel", buyer).status).isEqualTo(200);

        assertThat(pay(payment)).isEqualTo(200);

        JsonNode seen = orderSeenBySeller(order);
        assertThat(seen.get("status").asText()).isEqualTo("CANCELLED");
        assertThat(seen.get("escrowStatus").asText()).isEqualTo("HELD");
        assertThat(confirmDelivery(order, buyer)).isEqualTo(400);
    }

    private record Response(int status, JsonNode json) {}

    private Response send(MockHttpServletRequestBuilder request, String token) throws Exception {
        if (token != null) {
            request.header("Authorization", token);
        }
        var response = mockMvc.perform(request).andReturn().getResponse();
        return new Response(response.getStatus(), objectMapper.readTree(response.getContentAsString()));
    }

    private String register(String role) throws Exception {
        String id = UUID.randomUUID().toString();
        Response response = send(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RegisterRequest(
                        role + " " + id, id + "@lifecycle.test", "SecurePass123", "Test User", role))), null);
        assertThat(response.status).isEqualTo(201);
        return "Bearer " + response.json.get("token").asText();
    }

    private long createListing(int quantity) throws Exception {
        Response response = send(post("/api/marketplace/listings").contentType(MediaType.APPLICATION_JSON).content(
                "{\"produceName\":\"Maize\",\"pricePerUnit\":100,\"unit\":\"kg\",\"quantityAvailable\":" + quantity + "}"), seller);
        assertThat(response.status).isEqualTo(201);
        return response.json.get("id").asLong();
    }

    private MockHttpServletRequestBuilder orderRequest(long listing, int quantity) {
        return post("/api/marketplace/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"listingId\":" + listing + ",\"quantity\":" + quantity + "}");
    }

    private long placeOrder(long listing, int quantity) throws Exception {
        Response response = send(orderRequest(listing, quantity), buyer);
        assertThat(response.status).isEqualTo(201);
        return response.json.get("id").asLong();
    }

    private Response act(long order, String action, String token) throws Exception {
        return send(post("/api/marketplace/orders/" + order + "/" + action), token);
    }

    private int confirmDelivery(long order, String token) throws Exception {
        return send(post("/api/payments/orders/" + order + "/confirm-delivery"), token).status;
    }

    private JsonNode listing(long id) throws Exception {
        return byId("/api/marketplace/listings/mine", id);
    }

    private JsonNode orderSeenBySeller(long id) throws Exception {
        return byId("/api/marketplace/orders/against-my-listings", id);
    }

    private JsonNode byId(String url, long id) throws Exception {
        for (JsonNode node : send(get(url), seller).json) {
            if (node.get("id").asLong() == id) {
                return node;
            }
        }
        throw new AssertionError("No item " + id + " in " + url);
    }

    /** What /api/payments/initiate stores, without calling Paystack. */
    private EscrowTransaction startPayment(long orderId) throws Exception {
        JsonNode order = orderSeenBySeller(orderId);
        EscrowTransaction escrow = new EscrowTransaction();
        escrow.setOrderId(orderId);
        escrow.setBuyerOrganizationId(order.get("buyerOrganizationId").asLong());
        escrow.setAmount(new BigDecimal(order.get("totalAmount").asText()));
        escrow.setPaystackReference("IT-" + UUID.randomUUID());
        escrow.setStatus(EscrowStatus.PENDING);
        return escrowRepository.save(escrow);
    }

    private int pay(EscrowTransaction escrow) throws Exception {
        String body = "{\"event\":\"charge.success\",\"data\":{\"reference\":\"" + escrow.getPaystackReference()
                + "\",\"amount\":" + escrow.getAmount().movePointRight(2).longValueExact() + "}}";
        Mac mac = Mac.getInstance("HmacSHA512");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        String signature = HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        return send(post("/api/payments/webhook").contentType(MediaType.APPLICATION_JSON)
                .header("X-Paystack-Signature", signature).content(body), null).status;
    }

    private EscrowStatus escrowStatus(EscrowTransaction escrow) {
        return escrowRepository.findById(escrow.getId()).orElseThrow().getStatus();
    }
}
