package com.agriconnect.marketplace.repository;

import com.agriconnect.marketplace.entity.Listing;
import com.agriconnect.marketplace.entity.ListingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ListingRepository extends JpaRepository<Listing, Long> {
    /** Locks the row until commit, so concurrent orders cannot both take the same stock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Listing e where e.id = :id")
    Optional<Listing> findByIdForUpdate(@Param("id") Long id);

    List<Listing> findByStatus(ListingStatus status);
    List<Listing> findByOrganizationId(Long organizationId);
    long countByOrganizationIdAndStatus(Long organizationId, ListingStatus status);
}
