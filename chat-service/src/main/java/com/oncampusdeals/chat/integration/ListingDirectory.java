package com.oncampusdeals.chat.integration;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Looks up listings, which belong to marketplace-service. */
public interface ListingDirectory {

    /** Many listings in one call. Ids that do not exist are missing from the result. */
    Map<UUID, ListingInfo> findAll(Collection<UUID> listingIds);

    default Optional<ListingInfo> find(UUID listingId) {
        return Optional.ofNullable(findAll(List.of(listingId)).get(listingId));
    }
}
