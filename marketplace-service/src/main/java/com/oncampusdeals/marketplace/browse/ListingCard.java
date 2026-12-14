package com.oncampusdeals.marketplace.browse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.oncampusdeals.marketplace.advice.Deal;
import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;
import com.oncampusdeals.marketplace.listing.ListingStatus;

/** A listing as a card in a list: browse results and "My listings". The deal is null when the model has no opinion. */
public record ListingCard(
        UUID id,
        String title,
        BigDecimal price,
        Category category,
        Condition condition,
        ListingStatus status,
        String thumbnailUrl,
        UUID ownerId,
        String ownerName,
        Instant createdAt,
        Deal deal) {
}
