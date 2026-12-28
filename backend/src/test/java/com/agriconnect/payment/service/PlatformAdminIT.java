package com.agriconnect.payment.service;

import com.agriconnect.auth.dto.RegisterRequest;
import com.agriconnect.auth.entity.Role;
import com.agriconnect.auth.repository.OrganizationRepository;
import com.agriconnect.auth.repository.UserRepository;
import com.agriconnect.auth.service.PlatformAdminSetup;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Only the configured account is a platform admin, and it can settle reported orders and nothing else. */
@SpringBootTest(properties = {"app.platform-admin.email=Boss@platform.test", "app.platform-admin.password=" + PlatformAdminIT.PASSWORD})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlatformAdminIT {

    static final String PASSWORD = "a-long-test-password";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EscrowTransactionRepository escrowRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String admin;
    private String seller;
    private String buyer;

    @BeforeEach
    void signIn() throws Exception {
        Response login = send(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"boss@platform.test\",\"password\":\"" + PASSWORD + "\"}"), null);
        assertThat(login.json.get("role").asText()).isEqualTo("PLATFORM_ADMIN");
        admin = "Bearer " + login.json.get("token").asText();
        seller = register("OWNER", UUID.randomUUID() + "@admin.test");
        buyer = register("BUYER", UUID.randomUUID() + "@admin.test");
    }

    @Test
    void theRoleCannotBeObtainedAtSignUp_orByRegisteringTheAddressFirst() throws Exception {
        assertThat(send(registration("PLATFORM_ADMIN", UUID.randomUUID() + "@admin.test"), null).status).isEqualTo(400);

        String taken = UUID.randomUUID() + "@admin.test";
        register("BUYER", taken);
        setup(taken, PASSWORD).run(null);
        assertThat(userRepository.findByEmail(taken).orElseThrow().getRole()).isEqualTo(Role.BUYER);

        String fresh = UUID.randomUUID() + "@admin.test";
        assertThatThrownBy(() -> setup(fresh, "short").run(null)).isInstanceOf(IllegalStateException.class);
        assertThat(userRepository.findByEmail(fresh)).isEmpty();
    }

    @Test
    void onlyThePlatformAdminSeesAndSettlesDisputes() throws Exception {
        long order = reportedOrder();
        for (String token : new String[]{seller, buyer}) {
            assertThat(send(get("/api/admin/disputes"), token).status).isEqualTo(403);
            assertThat(settle(order, "PAY_SELLER", "Mine", token)).isEqualTo(403);
        }
        assertThat(send(get("/api/admin/disputes"), null).status).isEqualTo(401);
        assertThat(send(post("/api/payments/orders/" + order + "/confirm-delivery"), admin).status).isEqualTo(403);
    }

    @Test
    void settlingForTheSeller_releasesTheFundsOnce_andBothSidesSeeTheReason() throws Exception {
        long order = reportedOrder();
        assertThat(dispute(order).get("needsDecision").asBoolean()).isTrue();
        assertThat(settle(order, "PAY_SELLER", " ", admin)).isEqualTo(400);
        assertThat(settle(order, null, "No decision", admin)).isEqualTo(400);

        assertThat(settle(order, "PAY_SELLER", "Photos show good maize", admin)).isEqualTo(204);

        assertThat(escrowStatus(order)).isEqualTo(EscrowStatus.RELEASED);
        assertThat(dispute(order).get("needsDecision").asBoolean()).isFalse();
        assertThat(find("/api/marketplace/orders/mine", "id", order, buyer).get("resolutionNote").asText())
                .isEqualTo("Photos show good maize");
        assertThat(settle(order, "REFUND_BUYER", "Changed my mind", admin)).isEqualTo(400);
    }

    @Test
    void settlingForTheBuyer_approvesTheRefund_andTheSellerCannotBePaid() throws Exception {
        long order = reportedOrder();
        assertThat(settle(order, "REFUND_BUYER", "Never shipped", admin)).isEqualTo(204);

        JsonNode seen = find("/api/marketplace/orders/against-my-listings", "id", order, seller);
        assertThat(seen.get("refundApproved").asBoolean()).isTrue();
        assertThat(seen.get("resolutionNote").asText()).isEqualTo("Never shipped");
        assertThat(settle(order, "PAY_SELLER", "Changed my mind", admin)).isEqualTo(400);
        assertThat(send(post("/api/payments/orders/" + order + "/confirm-delivery"), buyer).status).isEqualTo(400);
    }

    @Test
    void anOrderWithoutAReport_isOutOfReach() throws Exception {
        long order = fulfilledOrder();
        assertThat(settle(order, "PAY_SELLER", "Just because", admin)).isEqualTo(400);
        assertThat(escrowStatus(order)).isEqualTo(EscrowStatus.HELD);
    }

    @Test
    void theAdminCanRetryAFailedRefund() throws Exception {
        long order = fulfilledOrder();
        jdbc.update("UPDATE escrow_transactions SET status = 'REFUND_FAILED', refund_note = 'Test' WHERE order_id = ?", order);
        assertThat(dispute(order).get("refundFailed").asBoolean()).isTrue();
        assertThat(send(post("/api/payments/orders/" + order + "/retry-refund"), admin).status).isEqualTo(204);
        assertThat(escrowStatus(order)).isEqualTo(EscrowStatus.REFUND_PENDING);
        // Leave nothing behind for other tests that process pending refunds.
        jdbc.update("UPDATE escrow_transactions SET status = 'REFUNDED' WHERE order_id = ?", order);
    }

    private PlatformAdminSetup setup(String email, String password) {
        return new PlatformAdminSetup(email, password, userRepository, organizationRepository, passwordEncoder);
    }

    private int settle(long order, String decision, String reason, String token) throws Exception {
        String value = decision == null ? "null" : "\"" + decision + "\"";
        return send(post("/api/admin/disputes/" + order + "/settle").contentType(MediaType.APPLICATION_JSON)
                .content("{\"decision\":" + value + ",\"reason\":\"" + reason + "\"}"), token).status;
    }

    private JsonNode dispute(long order) throws Exception {
        return find("/api/admin/disputes", "orderId", order, admin);
    }

    private JsonNode find(String url, String field, long id, String token) throws Exception {
        for (JsonNode node : send(get(url), token).json) {
            if (node.get(field).asLong() == id) {
                return node;
            }
        }
        throw new AssertionError("No order " + id + " in " + url);
    }

    private EscrowStatus escrowStatus(long order) {
        return escrowRepository.findByOrderIdInOrderById(java.util.List.of(order)).get(0).getStatus();
    }

    private long reportedOrder() throws Exception {
        long order = fulfilledOrder();
        assertThat(send(post("/api/payments/orders/" + order + "/report-problem").contentType(MediaType.APPLICATION_JSON)
                .content("{\"description\":\"Wrong maize\"}"), buyer).status).isEqualTo(204);
        return order;
    }

    private long fulfilledOrder() throws Exception {
        long listing = send(post("/api/marketplace/listings").contentType(MediaType.APPLICATION_JSON).content(
                "{\"produceName\":\"Maize\",\"pricePerUnit\":100,\"unit\":\"kg\",\"quantityAvailable\":10}"), seller)
                .json.get("id").asLong();
        JsonNode order = send(post("/api/marketplace/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"listingId\":" + listing + ",\"quantity\":2}"), buyer).json;
        long id = order.get("id").asLong();
        EscrowTransaction escrow = new EscrowTransaction();
        escrow.setOrderId(id);
        escrow.setBuyerOrganizationId(order.get("buyerOrganizationId").asLong());
        escrow.setAmount(new BigDecimal(order.get("totalAmount").asText()));
        escrow.setPaystackReference("IT-" + UUID.randomUUID());
        escrow.setStatus(EscrowStatus.HELD);
        escrowRepository.save(escrow);
        jdbc.update("UPDATE orders SET status = 'PAID' WHERE id = ?", id);
        assertThat(send(post("/api/marketplace/orders/" + id + "/fulfill"), seller).status).isEqualTo(200);
        return id;
    }

    private MockHttpServletRequestBuilder registration(String role, String email) throws Exception {
        return post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(
                new RegisterRequest(role + " " + UUID.randomUUID(), email, "SecurePass123", "Test User", role)));
    }

    private String register(String role, String email) throws Exception {
        Response response = send(registration(role, email), null);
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
}
