package com.oncampusdeals.chat.integration;

import java.util.UUID;

import com.oncampusdeals.chat.chat.ListingStatus;

/** What marketplace-service tells us about a listing. */
public record ListingInfo(UUID id, UUID ownerId, String title, ListingStatus status, String thumbnailUrl) {
}
