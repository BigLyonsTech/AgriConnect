package com.agriconnect.payment.repository;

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

    /** An order has one transaction per payment attempt, so there can be several. */
    List<EscrowTransaction> findByOrderIdInOrderById(Collection<Long> orderIds);
    List<EscrowTransaction> findByBuyerOrganizationId(Long buyerOrganizationId);
}
