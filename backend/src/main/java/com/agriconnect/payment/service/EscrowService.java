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
import org.springframework.security.access.AccessDeniedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class EscrowService {

    private static final Logger log = LoggerFactory.getLogger(EscrowService.class);

    private final EscrowTransactionRepository escrowTransactionRepository;
    private final OrderRepository orderRepository;
    private final MarketplaceService marketplaceService;
    private final PaystackClient paystackClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public EscrowService(EscrowTransactionRepository escrowTransactionRepository,
                          OrderRepository orderRepository,
                          MarketplaceService marketplaceService,
                          PaystackClient paystackClient) {
        this.escrowTransactionRepository = escrowTransactionRepository;
        this.orderRepository = orderRepository;
        this.marketplaceService = marketplaceService;
        this.paystackClient = paystackClient;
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

                Order order = marketplaceService.getOrderForUpdate(transaction.getOrderId());
                // The buyer can still complete an old Paystack page after cancelling, or after
                // paying through another one. The money did arrive, so it is recorded as HELD,
                // but it must not revive the order: it has to be refunded.
                if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
                    log.error("Refund needed: payment {} arrived for order {}, which is already {}",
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

        List<EscrowTransaction> transactions = escrowTransactionRepository.findByOrderIdInOrderById(List.of(orderId));
        // A duplicate payment is also HELD, but it is owed back to the buyer: release only once.
        if (transactions.stream().anyMatch(t -> t.getStatus() == EscrowStatus.RELEASED)) {
            throw new IllegalArgumentException("The funds for this order were already released");
        }
        EscrowTransaction transaction = transactions.stream()
                .filter(t -> t.getStatus() == EscrowStatus.HELD)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Funds must be HELD before they can be released"));
        transaction.setStatus(EscrowStatus.RELEASED);
        escrowTransactionRepository.save(transaction);
    }
}
