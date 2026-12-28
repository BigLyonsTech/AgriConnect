package com.agriconnect.payment.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * Thin wrapper around the real Paystack REST API. Needs a real secret key
 * (app.paystack.secret-key / PAYSTACK_SECRET_KEY env var) and internet access
 * to actually reach api.paystack.co - both are unavailable in the sandbox
 * this was written in, so this class compiles and is structurally correct
 * but was not exercised against the live API. Test it against Paystack's
 * test-mode keys on your machine before demoing.
 */
@Component
public class PaystackClient {

    private static final String FAILED = "Could not start the payment. Please try again in a few minutes.";
    private static final String REFUND_FAILED = "Could not reach the payment provider for a refund.";
    private static final int PAGE_SIZE = 100;
    private static final int MAX_PAGES = 50;

    /** Only tests change this. */
    @Value("${app.paystack.base-url:https://api.paystack.co}")
    private String baseUrl;

    @Value("${app.paystack.secret-key:}")
    private String secretKey;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    public record InitResult(String authorizationUrl, String accessCode, String reference) {}

    public InitResult initializeTransaction(String email, BigDecimal amountNaira, String reference) {
        if (secretKey == null || secretKey.isBlank()) {
            throw new PaystackException("Payments are not available right now",
                    new IllegalStateException("PAYSTACK_SECRET_KEY is not set"));
        }
        String body = initializeBody(email, amountNaira, reference);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/transaction/initialize"))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + secretKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode json = objectMapper.readTree(response.body());
            if (!json.path("status").asBoolean(false)) {
                throw new PaystackException(FAILED, new IllegalStateException(
                        "Paystack answered " + response.statusCode() + ": " + json.path("message").asText()));
            }
            JsonNode data = json.path("data");
            if (data.path("authorization_url").asText().isBlank() || data.path("reference").asText().isBlank()) {
                throw new PaystackException(FAILED, new IllegalStateException("Paystack reply has no payment link"));
            }
            return new InitResult(
                    data.path("authorization_url").asText(),
                    data.path("access_code").asText(),
                    data.path("reference").asText()
            );
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PaystackException(FAILED, e);
        } catch (java.io.IOException e) {
            throw new PaystackException(FAILED, e);
        }
    }

    /** Status is Paystack's own: pending, processing, processed, failed or needs-attention. */
    public record Refund(long id, String status, long amountKobo) {}

    public boolean isConfigured() {
        return secretKey != null && !secretKey.isBlank();
    }

    /**
     * Asks Paystack to refund a payment in full.
     *
     * @throws PaystackRejectedException if Paystack said no, so no money moved
     * @throws PaystackException         if the outcome is unknown: the refund may exist
     */
    public Refund createRefund(String reference, BigDecimal amountNaira) {
        String body = objectMapper.createObjectNode()
                .put("transaction", reference)
                .put("amount", amountNaira.movePointRight(2).longValueExact())
                .toString();
        return toRefund(callRefundApi(refundRequest("/refund")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build()));
    }

    public Refund fetchRefund(long refundId) {
        return toRefund(callRefundApi(refundRequest("/refund/" + refundId).GET().build()));
    }

    /**
     * Looks for a refund of this payment, ignoring failed ones. Paystack's list
     * has no filter by payment, so this pages through everything since then.
     */
    public Optional<Refund> findRefund(String reference, Instant since) {
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode refunds;
            try {
                refunds = callRefundApi(refundRequest("/refund?perPage=" + PAGE_SIZE + "&page=" + page
                        + "&from=" + since.truncatedTo(ChronoUnit.SECONDS)).GET().build());
            } catch (PaystackRejectedException e) {
                if (e.statusCode == 404) {
                    return Optional.empty();
                }
                throw e;
            }
            if (!refunds.isArray()) {
                throw new PaystackException(REFUND_FAILED, new IllegalStateException("Paystack's refund list has no data"));
            }
            for (JsonNode refund : refunds) {
                if (reference.equals(refund.path("transaction_reference").asText())
                        && !"failed".equals(refund.path("status").asText())) {
                    return Optional.of(toRefund(refund));
                }
            }
            if (refunds.size() < PAGE_SIZE) {
                return Optional.empty();
            }
        }
        // Answering "none" without having seen them all could cause a second refund.
        throw new PaystackException(REFUND_FAILED, new IllegalStateException("Too many refunds to search"));
    }

    private HttpRequest.Builder refundRequest(String path) {
        return HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + secretKey);
    }

    /** Returns the "data" part of the reply. */
    private JsonNode callRefundApi(HttpRequest request) {
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int code = response.statusCode();
            JsonNode json = objectMapper.readTree(response.body());
            if (code / 100 == 2 && json.path("status").asBoolean(false)) {
                return json.path("data");
            }
            IllegalStateException cause = new IllegalStateException(
                    "Paystack answered " + code + ": " + json.path("message").asText());
            // A 4xx is a clear no. After a timeout, rate limit or 5xx nobody knows.
            if (code / 100 == 4 && code != 408 && code != 429) {
                throw new PaystackRejectedException(REFUND_FAILED, cause, code);
            }
            throw new PaystackException(REFUND_FAILED, cause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PaystackException(REFUND_FAILED, e);
        } catch (java.io.IOException e) {
            throw new PaystackException(REFUND_FAILED, e);
        }
    }

    private static Refund toRefund(JsonNode data) {
        if (!data.path("id").canConvertToLong() || !data.path("amount").canConvertToLong()) {
            throw new PaystackException(REFUND_FAILED, new IllegalStateException("Paystack's reply has no refund id or amount"));
        }
        return new Refund(data.path("id").asLong(), data.path("status").asText(), data.path("amount").asLong());
    }

    /** Built with Jackson, not string formatting: a valid email address may contain quotes. */
    String initializeBody(String email, BigDecimal amountNaira, String reference) {
        // long, not int: an int overflows above about 21.4 million naira.
        long amountKobo = amountNaira.movePointRight(2).longValueExact();
        return objectMapper.createObjectNode()
                .put("email", email)
                .put("amount", amountKobo)
                .put("reference", reference)
                .toString();
    }

    /**
     * Verifies the X-Paystack-Signature header on an incoming webhook: it
     * must equal HMAC-SHA512(rawRequestBody, secretKey) in hex.
     */
    public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
        if (signatureHeader == null || secretKey == null || secretKey.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            byte[] hash = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            // Constant-time comparison so response timing reveals nothing about the expected value.
            return MessageDigest.isEqual(hex.toString().getBytes(StandardCharsets.UTF_8),
                    signatureHeader.toLowerCase().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }

    public static class PaystackException extends RuntimeException {
        public PaystackException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** Paystack understood the request and refused it. */
    public static class PaystackRejectedException extends PaystackException {
        private final int statusCode;

        public PaystackRejectedException(String message, Throwable cause, int statusCode) {
            super(message, cause);
            this.statusCode = statusCode;
        }
    }
}
