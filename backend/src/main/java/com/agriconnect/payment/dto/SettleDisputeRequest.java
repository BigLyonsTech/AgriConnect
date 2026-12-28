package com.agriconnect.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class SettleDisputeRequest {

    public enum Decision { REFUND_BUYER, PAY_SELLER }

    @NotNull(message = "Choose who gets the money")
    private Decision decision;

    @NotBlank(message = "Give a reason; the buyer and the seller will see it")
    @Size(max = 1000, message = "Reason cannot be longer than 1000 characters")
    private String reason;

    public Decision getDecision() { return decision; }
    public void setDecision(Decision decision) { this.decision = decision; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
