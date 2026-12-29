package com.agriconnect.payment.service;

import com.agriconnect.auth.dto.RegisterRequest;
import com.agriconnect.payment.entity.EscrowStatus;
import com.agriconnect.payment.entity.EscrowTransaction;
import com.agriconnect.payment.repository.EscrowTransactionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Automatic release, reported problems and refunds, against a local stand-in
 * for Paystack that follows its published API description.
 */
@SpringBootTest(properties = "app.paystack.secret-key=sk_test_refund_it_secret")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReleaseAndRefundIT {

    private static final FakePaystack PAYSTACK = new FakePaystack();

    @DynamicPropertySource
    static void paystackUrl(DynamicPropertyRegistry registry) {
        registry.add("app.paystack.base-url", PAYSTACK::url);
    }

    @AfterAll
    static void stopPaystack() {
        PAYSTACK.server.stop(0);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EscrowTransactionRepository escrowRepository;
    @Autowired private EscrowService escrowService;
    @Autowired private RefundService refundService;

    private String seller;
    private String buyer;

    @BeforeEach
    void registerBothSides() throws Exception {
        PAYSTACK.mode = Mode.PROCESS;
        seller = register("OWNER");
        buyer = register("BUYER");
    }

    @Test
    void fundsAreReleasedAfterSevenDays_butNotBefore() throws Exception {
        long order = placeOrder();
        EscrowTransaction payment = held(order);
        assertThat(marketplace(order, "fulfill", seller)).isEqualTo(200);
        assertThat(seen(order).get("autoReleaseAt").isNull()).isFalse();

        fulfilledDaysAgo(order, 6);
        escrowService.releaseOverdue();
        assertThat(status(payment)).isEqualTo(EscrowStatus.HELD);

        fulfilledDaysAgo(order, 8);
        escrowService.releaseOverdue();
        assertThat(status(payment)).isEqualTo(EscrowStatus.RELEASED);
        assertThat(report(order, buyer, "Too late")).isEqualTo(400);
    }

    @Test
    void aReportedProblemStopsTheRelease_untilTheBuyerConfirms() throws Exception {
        long order = placeOrder();
        EscrowTransaction payment = held(order);
        assertThat(report(order, buyer, "Not sent yet")).isEqualTo(400);
        assertThat(marketplace(order, "fulfill", seller)).isEqualTo(200);

        assertThat(report(order, register("BUYER"), "Not mine")).isEqualTo(403);
        assertThat(report(order, buyer, " ")).isEqualTo(400);
        assertThat(payments(order, "approve-refund", seller)).isEqualTo(400);
        assertThat(report(order, buyer, "Half of it is rotten")).isEqualTo(204);
        assertThat(report(order, buyer, "Again")).isEqualTo(400);
        assertThat(seen(order).get("problemDescription").asText()).isEqualTo("Half of it is rotten");
        assertThat(seen(order).get("autoReleaseAt").isNull()).isTrue();

        fulfilledDaysAgo(order, 30);
        escrowService.releaseOverdue();
        refundService.processRefunds();
        assertThat(status(payment)).isEqualTo(EscrowStatus.HELD);
        assertThat(PAYSTACK.sent(payment)).isZero();

        assertThat(payments(order, "confirm-delivery", buyer)).isEqualTo(204);
        assertThat(status(payment)).isEqualTo(EscrowStatus.RELEASED);
        assertThat(payments(order, "approve-refund", seller)).isEqualTo(400);
    }

    @Test
    void anApprovedRefundIsSentOnce_andTheSellerCannotBePaidAnymore() throws Exception {
        long order = placeOrder();
        EscrowTransaction payment = held(order);
        marketplace(order, "fulfill", seller);
        report(order, buyer, "Never arrived");

        assertThat(payments(order, "approve-refund", buyer)).isEqualTo(403);
        assertThat(payments(order, "approve-refund", register("OWNER"))).isEqualTo(403);
        assertThat(payments(order, "approve-refund", seller)).isEqualTo(204);
        assertThat(payments(order, "approve-refund", seller)).isEqualTo(400);
        assertThat(payments(order, "confirm-delivery", buyer)).isEqualTo(400);

        PAYSTACK.mode = Mode.PENDING;
        refundService.processRefunds();
        assertThat(status(payment)).isEqualTo(EscrowStatus.REFUND_PENDING);

        PAYSTACK.finishAll();
        refundService.processRefunds();
        refundService.processRefunds();
        assertThat(status(payment)).isEqualTo(EscrowStatus.REFUNDED);
        assertThat(PAYSTACK.sent(payment)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT refund_approved_by FROM orders WHERE id = ?", Long.class, order)).isNotNull();
    }

    @Test
    void paymentsOnCancelledOrders_andDuplicatePayments_areRefundedAutomatically() throws Exception {
        long cancelled = placeOrder();
        marketplace(cancelled, "cancel", buyer);
        EscrowTransaction late = held(cancelled);

        long paidTwice = placeOrder();
        EscrowTransaction first = held(paidTwice);
        EscrowTransaction second = held(paidTwice);

        long normal = placeOrder();
        EscrowTransaction untouched = held(normal);

        refundService.processRefunds();

        assertThat(status(late)).isEqualTo(EscrowStatus.REFUNDED);
        assertThat(status(first)).isEqualTo(EscrowStatus.HELD);
        assertThat(status(second)).isEqualTo(EscrowStatus.REFUNDED);
        assertThat(status(untouched)).isEqualTo(EscrowStatus.HELD);
        assertThat(PAYSTACK.sent(late)).isEqualTo(1);
    }

    @Test
    void aRefundWhoseReplyWasLost_isFoundAgain_notSentAgain() throws Exception {
        EscrowTransaction payment = lateCancelledPayment();
        PAYSTACK.mode = Mode.CREATE_BUT_ANSWER_500;
        refundService.processRefunds();
        assertThat(status(payment)).isEqualTo(EscrowStatus.REFUND_PENDING);

        PAYSTACK.mode = Mode.PROCESS;
        refundService.processRefunds();
        assertThat(status(payment)).isEqualTo(EscrowStatus.REFUNDED);
        assertThat(PAYSTACK.sent(payment)).isEqualTo(1);
    }

    @Test
    void aRefundThatNeverShowsUp_waitsForAPerson_whoCanRetryIt() throws Exception {
        EscrowTransaction payment = lateCancelledPayment();
        PAYSTACK.mode = Mode.ANSWER_500;
        refundService.processRefunds();
        PAYSTACK.mode = Mode.PROCESS;
        refundService.processRefunds();
        assertThat(status(payment)).isEqualTo(EscrowStatus.REFUND_PENDING);
        assertThat(PAYSTACK.sent(payment)).isEqualTo(1);

        jdbc.update("UPDATE escrow_transactions SET refund_sent_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofHours(2))), payment.getId());
        refundService.processRefunds();
        assertThat(status(payment)).isEqualTo(EscrowStatus.REFUND_FAILED);
        assertThat(PAYSTACK.sent(payment)).isEqualTo(1);

        assertThat(payments(payment.getOrderId(), "retry-refund", buyer)).isEqualTo(403);
        assertThat(payments(payment.getOrderId(), "retry-refund", seller)).isEqualTo(204);
        refundService.processRefunds();
        assertThat(status(payment)).isEqualTo(EscrowStatus.REFUNDED);
        assertThat(payments(payment.getOrderId(), "retry-refund", seller)).isEqualTo(400);
    }

    @Test
    void aRefusedRefund_isMarkedFailed_andNotRepeated() throws Exception {
        EscrowTransaction payment = lateCancelledPayment();
        PAYSTACK.mode = Mode.REFUSE;
        refundService.processRefunds();
        refundService.processRefunds();
        assertThat(status(payment)).isEqualTo(EscrowStatus.REFUND_FAILED);
        assertThat(PAYSTACK.sent(payment)).isEqualTo(1);
        assertThat(escrowRepository.findById(payment.getId()).orElseThrow().getRefundNote()).contains("Refused by test");
    }

    @Test
    void aFailedRefundOfADuplicate_isShownToTheSeller_besideTheHeldPayment() throws Exception {
        long order = placeOrder();
        held(order);
        held(order);
        PAYSTACK.mode = Mode.REFUSE;
        refundService.processRefunds();

        assertThat(seen(order).get("escrowStatus").asText()).isEqualTo("HELD");
        assertThat(seen(order).get("refundFailed").asBoolean()).isTrue();
    }

    private EscrowTransaction lateCancelledPayment() throws Exception {
        long order = placeOrder();
        marketplace(order, "cancel", buyer);
        return held(order);
    }

    private EscrowStatus status(EscrowTransaction payment) {
        return escrowRepository.findById(payment.getId()).orElseThrow().getStatus();
    }

    private void fulfilledDaysAgo(long order, int days) {
        jdbc.update("UPDATE orders SET fulfilled_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(days))), order);
    }

    /** A received payment, as the webhook leaves it. */
    private EscrowTransaction held(long orderId) throws Exception {
        JsonNode order = seen(orderId);
        EscrowTransaction escrow = new EscrowTransaction();
        escrow.setOrderId(orderId);
        escrow.setBuyerOrganizationId(order.get("buyerOrganizationId").asLong());
        escrow.setAmount(new BigDecimal(order.get("totalAmount").asText()));
        escrow.setPaystackReference("IT-" + UUID.randomUUID());
        escrow.setStatus(EscrowStatus.HELD);
        jdbc.update("UPDATE orders SET status = 'PAID' WHERE id = ? AND status = 'PENDING_PAYMENT'", orderId);
        return escrowRepository.save(escrow);
    }

    private int report(long order, String token, String text) throws Exception {
        return send(post("/api/payments/orders/" + order + "/report-problem").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("description", text))), token).status;
    }

    private int payments(long order, String action, String token) throws Exception {
        return send(post("/api/payments/orders/" + order + "/" + action), token).status;
    }

    private int marketplace(long order, String action, String token) throws Exception {
        return send(post("/api/marketplace/orders/" + order + "/" + action), token).status;
    }

    private JsonNode seen(long id) throws Exception {
        for (JsonNode node : send(get("/api/marketplace/orders/against-my-listings"), seller).json) {
            if (node.get("id").asLong() == id) {
                return node;
            }
        }
        throw new AssertionError("No order " + id);
    }

    private long placeOrder() throws Exception {
        long listing = send(post("/api/marketplace/listings").contentType(MediaType.APPLICATION_JSON).content(
                "{\"produceName\":\"Maize\",\"pricePerUnit\":100,\"unit\":\"kg\",\"quantityAvailable\":10}"), seller)
                .json.get("id").asLong();
        return send(post("/api/marketplace/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"listingId\":" + listing + ",\"quantity\":2}"), buyer).json.get("id").asLong();
    }

    private String register(String role) throws Exception {
        String id = UUID.randomUUID().toString();
        Response response = send(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RegisterRequest(
                        role + " " + id, id + "@refund.test", "SecurePass123", "Test User", role))), null);
        assertThat(response.status).isEqualTo(201);
        return "Bearer " + response.json.get("token").asText();
    }

    private record Response(int status, JsonNode json) {}

    private Response send(MockHttpServletRequestBuilder request, String token) throws Exception {
        if (token != null) {
            request.header("Authorization", token);
        }
        var response = mockMvc.perform(request).andReturn().getResponse();
        return new Response(response.getStatus(), objectMapper.readTree(response.getContentAsString()));
    }

    private enum Mode { PROCESS, PENDING, REFUSE, ANSWER_500, CREATE_BUT_ANSWER_500 }

    private static class FakePaystack {
        private record Stored(long id, String reference, long amount, String status) {}

        private final ObjectMapper mapper = new ObjectMapper();
        private final AtomicLong ids = new AtomicLong();
        private final Map<Long, Stored> refunds = new ConcurrentHashMap<>();
        private final List<String> requested = new CopyOnWriteArrayList<>();
        private final HttpServer server;
        private volatile Mode mode = Mode.PROCESS;

        FakePaystack() {
            try {
                server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            server.createContext("/refund", this::handle);
            server.start();
        }

        String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        long sent(EscrowTransaction payment) {
            return requested.stream().filter(payment.getPaystackReference()::equals).count();
        }

        void finishAll() {
            refunds.replaceAll((id, r) -> new Stored(id, r.reference, r.amount, "processed"));
        }

        private void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            if (exchange.getRequestMethod().equals("POST")) {
                JsonNode body = mapper.readTree(exchange.getRequestBody());
                requested.add(body.get("transaction").asText());
                if (mode == Mode.REFUSE) {
                    reply(exchange, 400, "{\"status\":false,\"message\":\"Refused by test\"}");
                    return;
                }
                if (mode == Mode.ANSWER_500) {
                    reply(exchange, 500, "{\"status\":false,\"message\":\"Broken\"}");
                    return;
                }
                Stored refund = new Stored(ids.incrementAndGet(), body.get("transaction").asText(),
                        body.get("amount").asLong(), mode == Mode.PENDING ? "pending" : "processed");
                refunds.put(refund.id, refund);
                if (mode == Mode.CREATE_BUT_ANSWER_500) {
                    reply(exchange, 500, "{\"status\":false,\"message\":\"Broken\"}");
                    return;
                }
                reply(exchange, 200, "{\"status\":true,\"data\":" + json(refund) + "}");
            } else if (path.equals("/refund")) {
                String all = String.join(",", refunds.values().stream().map(this::json).toList());
                reply(exchange, 200, "{\"status\":true,\"data\":[" + all + "]}");
            } else {
                Stored refund = refunds.get(Long.parseLong(path.substring("/refund/".length())));
                reply(exchange, 200, "{\"status\":true,\"data\":" + json(refund) + "}");
            }
        }

        private String json(Stored r) {
            return "{\"id\":" + r.id + ",\"transaction_reference\":\"" + r.reference + "\",\"amount\":" + r.amount
                    + ",\"status\":\"" + r.status + "\"}";
        }

        private void reply(HttpExchange exchange, int status, String body) throws IOException {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        }
    }
}
