package com.oncampusdeals.marketplace.browse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;
import com.oncampusdeals.marketplace.listing.ListingStatus;
import com.oncampusdeals.marketplace.media.MediaView;

/** Everything on the details page. */
public record ListingDetails(
        UUID id,
        String title,
        String description,
        BigDecimal price,
        Category category,
        Condition condition,
        ListingStatus status,
        Owner owner,
        List<MediaView> media,
        Instant createdAt,
        Instant updatedAt) {

    public record Owner(UUID userId, String name) {
    }
}
