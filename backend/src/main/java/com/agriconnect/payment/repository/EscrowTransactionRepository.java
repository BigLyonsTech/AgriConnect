package com.agriconnect.payment.repository;

import com.agriconnect.payment.entity.EscrowStatus;
import com.agriconnect.payment.entity.EscrowTransaction;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EscrowTransactionRepository extends JpaRepository<EscrowTransaction, Long> {
    /** Locks the row until commit, so a webhook and its retry cannot both be applied. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EscrowTransaction e where e.paystackReference = :reference")
    Optional<EscrowTransaction> findByPaystackReferenceForUpdate(@Param("reference") String reference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EscrowTransaction e where e.id = :id")
    Optional<EscrowTransaction> findByIdForUpdate(@Param("id") Long id);

    /** Lock the order first: every caller takes the locks in that order, so they cannot deadlock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EscrowTransaction e where e.orderId = :orderId order by e.id")
    List<EscrowTransaction> findByOrderIdForUpdate(@Param("orderId") Long orderId);

    /** Only the id, so the entity is first loaded under its lock and cannot be stale. */
    @Query("select e.orderId from EscrowTransaction e where e.paystackReference = :reference")
    Optional<Long> findOrderIdByPaystackReference(@Param("reference") String reference);

    @Query("select e.id from EscrowTransaction e where e.status = :status order by e.id")
    List<Long> findIdsByStatus(@Param("status") EscrowStatus status);

    /**
     * Orders holding money that is owed back: cancelled, refund approved, or paid
     * more than once. Demo payments never existed at Paystack.
     */
    @Query("""
            select distinct e.orderId from EscrowTransaction e, Order o
            where o.id = e.orderId and e.status = 'HELD' and e.paystackReference not like 'DEMO-%'
              and (o.status = 'CANCELLED' or o.refundApprovedAt is not null
                   or exists (select 1 from EscrowTransaction other
                              where other.orderId = e.orderId and other.id <> e.id
                                and other.status in ('HELD', 'RELEASED')))""")
    List<Long> findOrderIdsWithRefundOwed();

    /** An order has one transaction per payment attempt, so there can be several. */
    List<EscrowTransaction> findByOrderIdInOrderById(Collection<Long> orderIds);
    List<EscrowTransaction> findByBuyerOrganizationId(Long buyerOrganizationId);
}
