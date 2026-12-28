package com.agriconnect.payment.entity;

public enum EscrowStatus {
    PENDING,
    HELD,
    RELEASED,
    /** Owed back to the buyer; the refund is being sent or is on its way. */
    REFUND_PENDING,
    REFUNDED,
    /** Paystack refused the refund or its outcome is unclear: a person has to look and retry. */
    REFUND_FAILED,
    FAILED
}
