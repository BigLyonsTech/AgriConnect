package com.agriconnect.payment.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Not a BaseEntity for the same reason as Order/Listing - it's scoped by an
 * explicit buyerOrganizationId, checked in EscrowService, rather than the
 * blanket Hibernate tenantFilter.
 */
@Entity
@Table(name = "escrow_transactions")
public class EscrowTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "buyer_organization_id", nullable = false)
    private Long buyerOrganizationId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "paystack_reference", nullable = false, unique = true)
    private String paystackReference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EscrowStatus status;

    /** Paystack's id of the refund, once known. */
    @Column(name = "refund_id")
    private Long refundId;

    /** Committed before the refund is sent, so a lost reply cannot cause a second refund. */
    @Column(name = "refund_sent_at")
    private Instant refundSentAt;

    /** Why the refund needs a person. For operators; not shown to users. */
    @Column(name = "refund_note", length = 500)
    private String refundNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getBuyerOrganizationId() { return buyerOrganizationId; }
    public void setBuyerOrganizationId(Long buyerOrganizationId) { this.buyerOrganizationId = buyerOrganizationId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getPaystackReference() { return paystackReference; }
    public void setPaystackReference(String paystackReference) { this.paystackReference = paystackReference; }
    public EscrowStatus getStatus() { return status; }
    public void setStatus(EscrowStatus status) { this.status = status; }
    public Long getRefundId() { return refundId; }
    public void setRefundId(Long refundId) { this.refundId = refundId; }
    public Instant getRefundSentAt() { return refundSentAt; }
    public void setRefundSentAt(Instant refundSentAt) { this.refundSentAt = refundSentAt; }
    public String getRefundNote() { return refundNote; }
    public void setRefundNote(String refundNote) { this.refundNote = refundNote; }
    public Instant getCreatedAt() { return createdAt; }
}
