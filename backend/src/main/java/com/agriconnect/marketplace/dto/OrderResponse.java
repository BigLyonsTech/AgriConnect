package com.agriconnect.marketplace.dto;

import com.agriconnect.marketplace.entity.Order;
import com.agriconnect.payment.entity.EscrowStatus;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

public class OrderResponse {
    private Long id;
    private Long listingId;
    private Long buyerOrganizationId;
    private Long sellerOrganizationId;
    private BigDecimal quantity;
    private BigDecimal totalAmount;
    private String status;
    private String escrowStatus;
    private Instant autoReleaseAt;
    private Instant problemReportedAt;
    private String problemDescription;
    private boolean refundApproved;
    private boolean refundFailed;
    private String resolutionNote;
    private Instant createdAt;

    public static OrderResponse from(Order order, EscrowStatus escrowStatus, boolean refundFailed, int autoReleaseDays) {
        OrderResponse r = new OrderResponse();
        r.id = order.getId();
        r.listingId = order.getListingId();
        r.buyerOrganizationId = order.getBuyerOrganizationId();
        r.sellerOrganizationId = order.getSellerOrganizationId();
        r.quantity = order.getQuantity();
        r.totalAmount = order.getTotalAmount();
        r.status = order.getStatus().name();
        r.escrowStatus = escrowStatus == null ? null : escrowStatus.name();
        if (order.getFulfilledAt() != null && order.getProblemReportedAt() == null && escrowStatus == EscrowStatus.HELD) {
            r.autoReleaseAt = order.getFulfilledAt().plus(Duration.ofDays(autoReleaseDays));
        }
        r.problemReportedAt = order.getProblemReportedAt();
        r.problemDescription = order.getProblemDescription();
        r.refundApproved = order.getRefundApprovedAt() != null;
        r.refundFailed = refundFailed;
        r.resolutionNote = order.getResolutionNote();
        r.createdAt = order.getCreatedAt();
        return r;
    }

    public Long getId() { return id; }
    public Long getListingId() { return listingId; }
    public Long getBuyerOrganizationId() { return buyerOrganizationId; }
    public Long getSellerOrganizationId() { return sellerOrganizationId; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getStatus() { return status; }
    /** Null until the buyer has started a payment. */
    public String getEscrowStatus() { return escrowStatus; }
    /** When the funds go to the seller unless the buyer acts first; null if nothing is scheduled. */
    public Instant getAutoReleaseAt() { return autoReleaseAt; }
    public Instant getProblemReportedAt() { return problemReportedAt; }
    public String getProblemDescription() { return problemDescription; }
    public boolean isRefundApproved() { return refundApproved; }
    /** Any payment of this order, including a duplicate that escrowStatus does not show. */
    public boolean isRefundFailed() { return refundFailed; }
    /** Why a platform admin settled the order the way they did; null if none had to. */
    public String getResolutionNote() { return resolutionNote; }
    public Instant getCreatedAt() { return createdAt; }
}
