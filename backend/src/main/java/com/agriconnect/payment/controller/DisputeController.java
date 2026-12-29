package com.agriconnect.payment.controller;

import com.agriconnect.payment.dto.DisputeResponse;
import com.agriconnect.payment.dto.SettleDisputeRequest;
import com.agriconnect.payment.service.DisputeService;
import com.agriconnect.payment.service.EscrowService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Platform admin only. */
@RestController
@RequestMapping("/api/admin/disputes")
public class DisputeController {

    private final DisputeService disputeService;
    private final EscrowService escrowService;

    public DisputeController(DisputeService disputeService, EscrowService escrowService) {
        this.disputeService = disputeService;
        this.escrowService = escrowService;
    }

    @GetMapping
    public List<DisputeResponse> list() {
        return disputeService.list();
    }

    @PostMapping("/{orderId}/settle")
    public ResponseEntity<Void> settle(@PathVariable Long orderId, @Valid @RequestBody SettleDisputeRequest request) {
        escrowService.settleDispute(orderId,
                request.getDecision() == SettleDisputeRequest.Decision.REFUND_BUYER, request.getReason());
        return ResponseEntity.noContent().build();
    }
}
