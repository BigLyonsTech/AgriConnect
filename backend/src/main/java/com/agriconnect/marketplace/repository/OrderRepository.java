package com.agriconnect.marketplace.repository;

import com.agriconnect.marketplace.entity.Order;
import com.agriconnect.marketplace.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    /** Locks the row until commit, so status changes (pay, cancel, fulfil, release) run one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Order e where e.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    /** Fulfilled before the cutoff, still holding the money, and no problem reported. */
    @Query("""
            select o.id from Order o
            where o.status = 'FULFILLED' and o.problemReportedAt is null and o.fulfilledAt <= :cutoff
              and exists (select 1 from EscrowTransaction e where e.orderId = o.id and e.status = 'HELD')
              and not exists (select 1 from EscrowTransaction e where e.orderId = o.id and e.status = 'RELEASED')""")
    List<Long> findIdsDueForRelease(@Param("cutoff") Instant cutoff);

    /** What a platform admin sees: open disputes, failed refunds, and what was settled before. */
    @Query("""
            select o from Order o
            where o.resolvedAt is not null
               or (o.problemReportedAt is not null and o.refundApprovedAt is null
                   and exists (select 1 from EscrowTransaction e where e.orderId = o.id and e.status = 'HELD')
                   and not exists (select 1 from EscrowTransaction e where e.orderId = o.id and e.status = 'RELEASED'))
               or exists (select 1 from EscrowTransaction e where e.orderId = o.id and e.status = 'REFUND_FAILED')
            order by o.id desc""")
    List<Order> findForPlatformAdmin();

    List<Order> findByBuyerOrganizationId(Long buyerOrganizationId);
    List<Order> findBySellerOrganizationId(Long sellerOrganizationId);
    long countBySellerOrganizationIdAndStatus(Long sellerOrganizationId, OrderStatus status);
}
