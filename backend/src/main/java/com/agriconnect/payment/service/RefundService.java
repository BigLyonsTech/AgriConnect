package com.agriconnect.payment.service;

import com.agriconnect.marketplace.entity.Order;
import com.agriconnect.marketplace.entity.OrderStatus;
import com.agriconnect.marketplace.repository.OrderRepository;
import com.agriconnect.payment.client.PaystackClient;
import com.agriconnect.payment.client.PaystackClient.PaystackException;
import com.agriconnect.payment.client.PaystackClient.PaystackRejectedException;
import com.agriconnect.payment.client.PaystackClient.Refund;
import com.agriconnect.payment.entity.EscrowStatus;
import com.agriconnect.payment.entity.EscrowTransaction;
import com.agriconnect.payment.repository.EscrowTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Sends money back to buyers. A payment is owed back when its order was
 * cancelled, when the order was already paid by another payment, or when the
 * seller approved a refund. Money on an open dispute is never touched.
 *
 * A refund must not be sent twice, and a call to Paystack can time out after
 * Paystack acted on it. So the intent to send is committed first, Paystack is
 * asked for an existing refund before sending, and an unclear outcome is never
 * sent again automatically. No database lock is held during a call to Paystack.
 */
@Service
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);
    /** How long a refund with an unknown outcome may take to show up at Paystack. */
    private static final Duration UNKNOWN_OUTCOME_GRACE = Duration.ofHours(1);

    private final EscrowTransactionRepository escrowRepository;
    private final OrderRepository orderRepository;
    private final PaystackClient paystackClient;
    private final TransactionTemplate tx;

    public RefundService(EscrowTransactionRepository escrowRepository, OrderRepository orderRepository,
                         PaystackClient paystackClient, PlatformTransactionManager transactionManager) {
        this.escrowRepository = escrowRepository;
        this.orderRepository = orderRepository;
        this.paystackClient = paystackClient;
        this.tx = new TransactionTemplate(transactionManager);
    }

    public void processRefunds() {
        if (!paystackClient.isConfigured()) {
            return;
        }
        for (Long orderId : escrowRepository.findOrderIdsWithRefundOwed()) {
            guarded("order " + orderId, () -> tx.executeWithoutResult(s -> claimOwed(orderId)));
        }
        for (Long id : escrowRepository.findIdsByStatus(EscrowStatus.REFUND_PENDING)) {
            guarded("escrow " + id, () -> advance(id));
        }
    }

    /** One failure must not stop the refunds of other buyers; the next run tries again. */
    private void guarded(String what, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException e) {
            log.warn("Refund step failed for {}, will try again", what, e);
        }
    }

    private void claimOwed(Long orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId).orElseThrow();
        List<EscrowTransaction> payments = escrowRepository.findByOrderIdForUpdate(orderId);
        boolean refundAll = order.getStatus() == OrderStatus.CANCELLED || order.getRefundApprovedAt() != null;
        // Otherwise one payment belongs to the order: the released one, or else the
        // first held one, which is also the one a release would pick.
        boolean kept = refundAll || payments.stream().anyMatch(p -> p.getStatus() == EscrowStatus.RELEASED);
        for (EscrowTransaction payment : payments) {
            if (payment.getStatus() != EscrowStatus.HELD) {
                continue;
            }
            if (!kept) {
                kept = true;
                continue;
            }
            payment.setStatus(EscrowStatus.REFUND_PENDING);
            log.info("Refunding payment {} of order {}", payment.getPaystackReference(), orderId);
        }
    }

    private void advance(Long id) {
        EscrowTransaction payment = escrowRepository.findById(id).orElseThrow();
        String reference = payment.getPaystackReference();
        if (payment.getRefundId() != null) {
            record(id, paystackClient.fetchRefund(payment.getRefundId()));
            return;
        }
        // Covers a lost reply, and a refund someone made in the Paystack dashboard.
        Optional<Refund> existing = paystackClient.findRefund(reference, payment.getCreatedAt());
        if (existing.isPresent()) {
            record(id, existing.get());
            return;
        }
        if (payment.getRefundSentAt() != null) {
            if (payment.getRefundSentAt().isBefore(Instant.now().minus(UNKNOWN_OUTCOME_GRACE))) {
                fail(id, "Paystack did not confirm the refund");
            }
            return;
        }
        if (!Boolean.TRUE.equals(tx.execute(s -> markSent(id)))) {
            return;
        }
        try {
            record(id, paystackClient.createRefund(reference, payment.getAmount()));
        } catch (PaystackRejectedException e) {
            fail(id, e.getCause().getMessage());
        } catch (PaystackException e) {
            log.warn("Unclear outcome for the refund of {}; will look it up at Paystack", reference, e);
        }
    }

    /** True for exactly one caller, even with several servers running the job. */
    private boolean markSent(Long id) {
        EscrowTransaction payment = escrowRepository.findByIdForUpdate(id).orElseThrow();
        if (payment.getStatus() != EscrowStatus.REFUND_PENDING || payment.getRefundSentAt() != null) {
            return false;
        }
        payment.setRefundSentAt(Instant.now());
        return true;
    }

    private void record(Long id, Refund refund) {
        tx.executeWithoutResult(s -> {
            EscrowTransaction payment = escrowRepository.findByIdForUpdate(id).orElseThrow();
            if (payment.getStatus() != EscrowStatus.REFUND_PENDING) {
                return;
            }
            payment.setRefundId(refund.id());
            if (refund.amountKobo() != payment.getAmount().movePointRight(2).longValueExact()) {
                markFailed(payment, "Paystack refunded " + refund.amountKobo() + " kobo, not the full amount");
            } else if ("processed".equals(refund.status())) {
                payment.setStatus(EscrowStatus.REFUNDED);
                payment.setRefundNote(null);
                log.info("Refund of {} completed", payment.getPaystackReference());
            } else if ("failed".equals(refund.status()) || "needs-attention".equals(refund.status())) {
                markFailed(payment, "Paystack reports the refund as " + refund.status());
            }
        });
    }

    private void fail(Long id, String note) {
        tx.executeWithoutResult(s -> {
            EscrowTransaction payment = escrowRepository.findByIdForUpdate(id).orElseThrow();
            if (payment.getStatus() == EscrowStatus.REFUND_PENDING) {
                markFailed(payment, note);
            }
        });
    }

    private void markFailed(EscrowTransaction payment, String note) {
        payment.setStatus(EscrowStatus.REFUND_FAILED);
        payment.setRefundNote(note.length() > 500 ? note.substring(0, 500) : note);
        log.error("Refund of {} needs a person: {}", payment.getPaystackReference(), note);
    }
}
