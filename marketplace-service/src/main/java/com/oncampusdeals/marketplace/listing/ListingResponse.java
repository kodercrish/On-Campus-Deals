package com.oncampusdeals.marketplace.listing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** What the write endpoints (create, edit, sold, relist) answer with. */
public record ListingResponse(
        UUID id,
        UUID ownerId,
        String title,
        String description,
        BigDecimal price,
        Category category,
        Condition condition,
        ListingStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public static ListingResponse from(Listing listing) {
        return new ListingResponse(listing.getId(), listing.getOwnerId(), listing.getTitle(),
                listing.getDescription(), listing.getPrice(), listing.getCategory(), listing.getCondition(),
                listing.getStatus(), listing.getCreatedAt(), listing.getUpdatedAt());
    }
}
