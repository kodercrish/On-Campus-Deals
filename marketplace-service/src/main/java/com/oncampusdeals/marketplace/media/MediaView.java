package com.oncampusdeals.marketplace.media;

import java.util.UUID;

/** A finished file as shown to a user, with a short-lived URL to load it from. */
public record MediaView(UUID id, MediaType type, String url, int position) {
}
