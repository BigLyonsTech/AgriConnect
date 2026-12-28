package com.agriconnect.payment.service;

import com.agriconnect.common.exception.NotFoundException;
import com.agriconnect.common.security.SecurityUtils;
import com.agriconnect.marketplace.entity.Order;
import com.agriconnect.marketplace.entity.OrderStatus;
import com.agriconnect.marketplace.repository.OrderRepository;
import com.agriconnect.marketplace.service.MarketplaceService;
import com.agriconnect.payment.client.PaystackClient;
import com.agriconnect.payment.dto.EscrowInitiateRequest;
import com.agriconnect.payment.dto.EscrowInitiateResponse;
import com.agriconnect.payment.entity.EscrowStatus;
import com.agriconnect.payment.entity.EscrowTransaction;
import com.agriconnect.payment.repository.EscrowTransactionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class EscrowService {

    private static final Logger log = LoggerFactory.getLogger(EscrowService.class);

    private final EscrowTransactionRepository escrowTransactionRepository;
    private final OrderRepository orderRepository;
    private final MarketplaceService marketplaceService;
    private final PaystackClient paystackClient;
    private final TransactionTemplate tx;

    @Value("${app.escrow.auto-release-days:7}")
    private int autoReleaseDays;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public EscrowService(EscrowTransactionRepository escrowTransactionRepository,
                          OrderRepository orderRepository,
                          MarketplaceService marketplaceService,
                          PaystackClient paystackClient,
                          PlatformTransactionManager transactionManager) {
        this.escrowTransactionRepository = escrowTransactionRepository;
        this.orderRepository = orderRepository;
        this.marketplaceService = marketplaceService;
        this.paystackClient = paystackClient;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @Transactional
    public EscrowInitiateResponse initiatePayment(EscrowInitiateRequest request) {
        SecurityUtils.requireRole("BUYER");

        Order order = marketplaceService.getOrder(request.getOrderId());
        if (!order.getBuyerOrganizationId().equals(SecurityUtils.currentTenantId())) {
            throw new AccessDeniedException("This order does not belong to your organization");
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new IllegalArgumentException("This order is not awaiting payment");
        }

        String reference = "agc_" + UUID.randomUUID();
        PaystackClient.InitResult result = paystackClient.initializeTransaction(
                request.getPayerEmail(), order.getTotalAmount(), reference);

        EscrowTransaction transaction = new EscrowTransaction();
        transaction.setOrderId(order.getId());
        transaction.setBuyerOrganizationId(SecurityUtils.currentTenantId());
        transaction.setAmount(order.getTotalAmount());
        transaction.setPaystackReference(result.reference());
        transaction.setStatus(EscrowStatus.PENDING);
        escrowTransactionRepository.save(transaction);

        return new EscrowInitiateResponse(result.authorizationUrl(), result.reference(), order.getTotalAmount());
    }

    /**
     * Called by Paystack's servers, not the frontend - no JWT is present, so
     * this endpoint is permitted through Spring Security and authenticates
     * itself purely via the HMAC signature (see PaystackClient).
     */
    @Transactional
    public void handleWebhook(String rawBody, String signatureHeader) {
        if (!paystackClient.verifyWebhookSignature(rawBody, signatureHeader)) {
            throw new IllegalArgumentException("Invalid Paystack webhook signature");
        }

        try {
            JsonNode event = objectMapper.readTree(rawBody);
            String eventType = event.path("event").asText();
            String reference = event.path("data").path("reference").asText();

            if ("charge.success".equals(eventType)) {
                // The order is locked before its payment, as everywhere else, so they cannot deadlock.
                Long orderId = escrowTransactionRepository.findOrderIdByPaystackReference(reference)
                        .orElseThrow(() -> new NotFoundException("No escrow transaction for reference: " + reference));
                Order order = marketplaceService.getOrderForUpdate(orderId);
                EscrowTransaction transaction = escrowTransactionRepository.findByPaystackReferenceForUpdate(reference)
                        .orElseThrow(() -> new NotFoundException("No escrow transaction for reference: " + reference));
                // Paystack retries webhooks, so the same event can arrive again after the
                // funds were released. Only PENDING -> HELD is a valid move; anything else
                // is a duplicate and is acknowledged without changing state.
                if (transaction.getStatus() != EscrowStatus.PENDING) {
                    log.info("Ignoring duplicate charge.success for {} (escrow is {})", reference, transaction.getStatus());
                    return;
                }
                // Paystack reports amounts in kobo. A mismatch means the charge was not for this order.
                long paidKobo = event.path("data").path("amount").asLong(-1);
                long expectedKobo = transaction.getAmount().movePointRight(2).longValueExact();
                if (paidKobo != expectedKobo) {
                    log.warn("charge.success for {} paid {} kobo, expected {}; not marking as paid",
                            reference, paidKobo, expectedKobo);
                    throw new IllegalArgumentException("Paid amount does not match the order total");
                }
                transaction.setStatus(EscrowStatus.HELD);
                escrowTransactionRepository.save(transaction);

                // The buyer can still complete an old Paystack page after cancelling, or after
                // paying through another one. The money did arrive, so it is recorded as HELD,
                // but it must not revive the order: RefundService sends it back.
                if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
                    log.warn("Refund owed: payment {} arrived for order {}, which is already {}",
                            reference, order.getId(), order.getStatus());
                    return;
                }
                order.setStatus(OrderStatus.PAID);
                orderRepository.save(order);
            }
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("Malformed webhook payload");
        }
    }

    /**
     * The buyer confirms a fulfilled order arrived, which releases the held
     * funds to the seller. Only the buyer can do this: a seller able to release
     * their own funds would defeat the escrow. In a real deployment this
     * would call Paystack's Transfer API to actually move money to the
     * seller's registered account; that call needs a verified payout
     * recipient set up per-organization, which is out of scope here, so this
     * is a state transition that documents the intended flow.
     */
    @Transactional
    public void confirmDelivery(Long orderId) {
        SecurityUtils.requireRole("BUYER");

        Order order = marketplaceService.getOrderForUpdate(orderId);
        if (!order.getBuyerOrganizationId().equals(SecurityUtils.currentTenantId())) {
            throw new AccessDeniedException("This order does not belong to your organization");
        }

        if (order.getStatus() != OrderStatus.FULFILLED) {
            throw new IllegalArgumentException("The seller has not marked this order as fulfilled yet");
        }
        if (order.getRefundApprovedAt() != null) {
            throw new IllegalArgumentException("A refund was already approved for this order");
        }
        releaseHeldFunds(orderId);
    }

    /** Releases the funds of fulfilled orders whose buyer neither confirmed nor reported a problem in time. */
    public void releaseOverdue() {
        Instant cutoff = Instant.now().minus(Duration.ofDays(autoReleaseDays));
        for (Long orderId : orderRepository.findIdsDueForRelease(cutoff)) {
            try {
                tx.executeWithoutResult(s -> releaseIfStillDue(orderId));
            } catch (RuntimeException e) {
                // One bad order must not block the others; the next run tries again.
                log.warn("Could not release the funds of order {} automatically", orderId, e);
            }
        }
    }

    private void releaseIfStillDue(Long orderId) {
        Order order = marketplaceService.getOrderForUpdate(orderId);
        // The buyer may have reported a problem since the query ran.
        if (order.getStatus() != OrderStatus.FULFILLED || order.getProblemReportedAt() != null) {
            return;
        }
        releaseHeldFunds(orderId);
        log.info("Released the funds of order {}: no word from the buyer in {} days", orderId, autoReleaseDays);
    }

    /** The caller holds the lock on the order. */
    private void releaseHeldFunds(Long orderId) {
        heldPayment(orderId).setStatus(EscrowStatus.RELEASED);
    }

    /** The payment that belongs to the order. Any other HELD one is a duplicate, owed back to the buyer. */
    private EscrowTransaction heldPayment(Long orderId) {
        List<EscrowTransaction> transactions = escrowTransactionRepository.findByOrderIdForUpdate(orderId);
        if (transactions.stream().anyMatch(t -> t.getStatus() == EscrowStatus.RELEASED)) {
            throw new IllegalArgumentException("The funds for this order were already released");
        }
        return transactions.stream()
                .filter(t -> t.getStatus() == EscrowStatus.HELD)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No funds are being held for this order"));
    }

    /** Stops the automatic release. The funds stay held until the buyer confirms or the seller refunds. */
    @Transactional
    public void reportProblem(Long orderId, String description) {
        SecurityUtils.requireRole("BUYER");
        Order order = marketplaceService.getOrderForUpdate(orderId);
        if (!order.getBuyerOrganizationId().equals(SecurityUtils.currentTenantId())) {
            throw new AccessDeniedException("This order does not belong to your organization");
        }
        if (order.getStatus() != OrderStatus.FULFILLED) {
            throw new IllegalArgumentException("You can report a problem once the seller has marked the order as fulfilled");
        }
        if (order.getProblemReportedAt() != null) {
            throw new IllegalArgumentException("You already reported a problem with this order");
        }
        heldPayment(orderId);
        order.setProblemReportedAt(Instant.now());
        order.setProblemDescription(description.trim());
    }

    /**
     * The manual half of refunds: the buyer asks by reporting a problem and the
     * seller agrees, so neither side can move disputed money alone. RefundService
     * then sends it.
     */
    @Transactional
    public void approveRefund(Long orderId) {
        Order order = orderOfSellerManager(orderId);
        if (order.getProblemReportedAt() == null) {
            throw new IllegalArgumentException("The buyer has not reported a problem with this order");
        }
        if (order.getRefundApprovedAt() != null) {
            throw new IllegalArgumentException("A refund was already approved for this order");
        }
        heldPayment(orderId);
        order.setRefundApprovedAt(Instant.now());
        order.setRefundApprovedBy(SecurityUtils.currentUserId());
    }

    /**
     * A platform admin decides a reported problem the two sides could not settle.
     * Orders without a report stay out of reach, and the reason is stored.
     */
    @Transactional
    public void settleDispute(Long orderId, boolean refundBuyer, String reason) {
        SecurityUtils.requireRole("PLATFORM_ADMIN");
        Order order = marketplaceService.getOrderForUpdate(orderId);
        if (order.getProblemReportedAt() == null) {
            throw new IllegalArgumentException("The buyer has not reported a problem with this order");
        }
        if (order.getRefundApprovedAt() != null) {
            throw new IllegalArgumentException("A refund was already approved for this order");
        }
        Instant now = Instant.now();
        if (refundBuyer) {
            heldPayment(orderId);
            order.setRefundApprovedAt(now);
            order.setRefundApprovedBy(SecurityUtils.currentUserId());
        } else {
            releaseHeldFunds(orderId);
        }
        order.setResolvedAt(now);
        order.setResolvedBy(SecurityUtils.currentUserId());
        order.setResolutionNote(reason.trim());
        log.info("Platform admin {} settled order {} for the {}", SecurityUtils.currentUserId(), orderId,
                refundBuyer ? "buyer" : "seller");
    }

    /** Puts failed refunds back in the queue. RefundService first checks Paystack for an existing refund. */
    @Transactional
    public void retryRefund(Long orderId) {
        if ("PLATFORM_ADMIN".equals(SecurityUtils.currentRole())) {
            marketplaceService.getOrderForUpdate(orderId);
        } else {
            orderOfSellerManager(orderId);
        }
        List<EscrowTransaction> failed = escrowTransactionRepository.findByOrderIdForUpdate(orderId).stream()
                .filter(t -> t.getStatus() == EscrowStatus.REFUND_FAILED).toList();
        if (failed.isEmpty()) {
            throw new IllegalArgumentException("This order has no failed refund");
        }
        for (EscrowTransaction transaction : failed) {
            transaction.setStatus(EscrowStatus.REFUND_PENDING);
            transaction.setRefundId(null);
            transaction.setRefundSentAt(null);
        }
    }

    private Order orderOfSellerManager(Long orderId) {
        SecurityUtils.requireRole("OWNER", "ADMIN");
        Order order = marketplaceService.getOrderForUpdate(orderId);
        if (!order.getSellerOrganizationId().equals(SecurityUtils.currentTenantId())) {
            throw new AccessDeniedException("This order does not belong to your organization's listings");
        }
        return order;
    }
}
