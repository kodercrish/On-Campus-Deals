package com.oncampusdeals.marketplace.browse;

import java.util.UUID;

import com.oncampusdeals.marketplace.listing.ListingStatus;

/** What chat-service needs to know about a listing. Includes removed listings. */
public record ListingSummary(UUID id, UUID ownerId, String title, ListingStatus status, String thumbnailUrl) {
}
