package com.agriconnect.marketplace.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Also does NOT extend BaseEntity, for the same reason as Listing: an Order
 * legitimately spans two tenants (the buyer's organization and the seller's
 * organization). Instead of one tenant_id, it carries both explicitly, and
 * MarketplaceService checks the right one depending on whether the caller is
 * viewing "my purchases" or "orders against my listings".
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "listing_id", nullable = false)
    private Long listingId;

    @Column(name = "buyer_organization_id", nullable = false)
    private Long buyerOrganizationId;

    @Column(name = "seller_organization_id", nullable = false)
    private Long sellerOrganizationId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(name = "fulfilled_at")
    private Instant fulfilledAt;

    /** Set once the buyer reports a problem; stops the automatic release. */
    @Column(name = "problem_reported_at")
    private Instant problemReportedAt;

    @Column(name = "problem_description", length = 1000)
    private String problemDescription;

    @Column(name = "refund_approved_at")
    private Instant refundApprovedAt;

    /** The user who approved the refund, kept as an audit trail. */
    @Column(name = "refund_approved_by")
    private Long refundApprovedBy;

    /** Set when a platform admin settled the reported problem. */
    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "resolved_by")
    private Long resolvedBy;

    /** The admin's reason, shown to both sides. */
    @Column(name = "resolution_note", length = 1000)
    private String resolutionNote;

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
    public Long getListingId() { return listingId; }
    public void setListingId(Long listingId) { this.listingId = listingId; }
    public Long getBuyerOrganizationId() { return buyerOrganizationId; }
    public void setBuyerOrganizationId(Long buyerOrganizationId) { this.buyerOrganizationId = buyerOrganizationId; }
    public Long getSellerOrganizationId() { return sellerOrganizationId; }
    public void setSellerOrganizationId(Long sellerOrganizationId) { this.sellerOrganizationId = sellerOrganizationId; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public Instant getFulfilledAt() { return fulfilledAt; }
    public void setFulfilledAt(Instant fulfilledAt) { this.fulfilledAt = fulfilledAt; }
    public Instant getProblemReportedAt() { return problemReportedAt; }
    public void setProblemReportedAt(Instant problemReportedAt) { this.problemReportedAt = problemReportedAt; }
    public String getProblemDescription() { return problemDescription; }
    public void setProblemDescription(String problemDescription) { this.problemDescription = problemDescription; }
    public Instant getRefundApprovedAt() { return refundApprovedAt; }
    public void setRefundApprovedAt(Instant refundApprovedAt) { this.refundApprovedAt = refundApprovedAt; }
    public Long getRefundApprovedBy() { return refundApprovedBy; }
    public void setRefundApprovedBy(Long refundApprovedBy) { this.refundApprovedBy = refundApprovedBy; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public Long getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(Long resolvedBy) { this.resolvedBy = resolvedBy; }
    public String getResolutionNote() { return resolutionNote; }
    public void setResolutionNote(String resolutionNote) { this.resolutionNote = resolutionNote; }
    public Instant getCreatedAt() { return createdAt; }
}
