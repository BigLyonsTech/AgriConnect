package com.agriconnect.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** An order as a platform admin sees it. needsDecision and refundFailed say what is left to do. */
public record DisputeResponse(Long orderId, String produceName, BigDecimal totalAmount,
                              String buyerName, String sellerName,
                              Instant problemReportedAt, String problemDescription,
                              boolean needsDecision, boolean refundFailed, String refundNote,
                              Instant resolvedAt, String resolutionNote, boolean refundApproved) {
}
