package com.oncampusdeals.marketplace.media;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MediaRepository extends JpaRepository<ListingMedia, UUID> {

    Optional<ListingMedia> findByIdAndListingId(UUID id, UUID listingId);

    List<ListingMedia> findByListingIdAndStatusOrderByPositionAsc(UUID listingId, MediaStatus status);

    List<ListingMedia> findByListingIdInAndStatusOrderByPositionAsc(Collection<UUID> listingIds, MediaStatus status);

    List<ListingMedia> findByStatusAndCreatedAtBefore(MediaStatus status, Instant before);

    /** Files that count against the limit: finished ones, plus uploads whose permit is still valid. */
    @Query("select count(m) from ListingMedia m where m.listingId = :listingId and m.type = :type "
            + "and (m.status = :ready or m.createdAt > :permitsSince)")
    long countUsedSlots(@Param("listingId") UUID listingId, @Param("type") MediaType type,
            @Param("ready") MediaStatus ready, @Param("permitsSince") Instant permitsSince);

    @Query("select coalesce(max(m.position), -1) from ListingMedia m where m.listingId = :listingId")
    int maxPosition(@Param("listingId") UUID listingId);
}
