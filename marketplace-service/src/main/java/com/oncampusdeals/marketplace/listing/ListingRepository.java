package com.oncampusdeals.marketplace.listing;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ListingRepository extends JpaRepository<Listing, UUID>, JpaSpecificationExecutor<Listing> {

    List<Listing> findByOwnerIdAndStatusInOrderByCreatedAtDesc(UUID ownerId, Collection<ListingStatus> statuses);
}
