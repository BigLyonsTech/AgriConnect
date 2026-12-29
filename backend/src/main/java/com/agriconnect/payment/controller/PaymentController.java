package com.agriconnect.payment.controller;

import com.agriconnect.payment.dto.EscrowInitiateRequest;
import com.agriconnect.payment.dto.EscrowInitiateResponse;
import com.agriconnect.payment.dto.ReportProblemRequest;
import com.agriconnect.payment.service.EscrowService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final EscrowService escrowService;

    public PaymentController(EscrowService escrowService) {
        this.escrowService = escrowService;
    }

    @PostMapping("/initiate")
    public ResponseEntity<EscrowInitiateResponse> initiate(@Valid @RequestBody EscrowInitiateRequest request) {
        return ResponseEntity.ok(escrowService.initiatePayment(request));
    }

    /**
     * Public endpoint - Paystack's servers call this directly, with no JWT.
     * Authenticity is verified via the X-Paystack-Signature HMAC header
     * instead (see PaystackClient.verifyWebhookSignature).
     */
    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(@RequestBody String rawBody,
                                         @RequestHeader(value = "X-Paystack-Signature", required = false) String signature) {
        escrowService.handleWebhook(rawBody, signature);
        return ResponseEntity.ok().build();
    }

    /** Buyer only: confirms the goods arrived and releases the escrow to the seller. */
    @PostMapping("/orders/{orderId}/confirm-delivery")
    public ResponseEntity<Void> confirmDelivery(@PathVariable Long orderId) {
        escrowService.confirmDelivery(orderId);
        return ResponseEntity.noContent().build();
    }

    /** Buyer only: stops the automatic release until the buyer confirms or the seller refunds. */
    @PostMapping("/orders/{orderId}/report-problem")
    public ResponseEntity<Void> reportProblem(@PathVariable Long orderId, @Valid @RequestBody ReportProblemRequest request) {
        escrowService.reportProblem(orderId, request.getDescription());
        return ResponseEntity.noContent().build();
    }

    /** Seller's owner or admin only: agrees to refund an order the buyer reported. */
    @PostMapping("/orders/{orderId}/approve-refund")
    public ResponseEntity<Void> approveRefund(@PathVariable Long orderId) {
        escrowService.approveRefund(orderId);
        return ResponseEntity.noContent().build();
    }

    /** Seller's owner or admin, or a platform admin: tries a failed refund again. */
    @PostMapping("/orders/{orderId}/retry-refund")
    public ResponseEntity<Void> retryRefund(@PathVariable Long orderId) {
        escrowService.retryRefund(orderId);
        return ResponseEntity.noContent().build();
    }
}
