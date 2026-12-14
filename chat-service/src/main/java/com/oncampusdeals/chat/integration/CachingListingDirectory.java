package com.oncampusdeals.chat.integration;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.oncampusdeals.chat.common.ChatProperties;

/**
 * Remembers each listing for a few seconds so that sending ten messages does not mean ten calls
 * to marketplace-service. The price: a listing marked SOLD may still accept messages for up to
 * that long. It wraps the real client and implements the same interface, so ChatService does
 * not know the cache exists.
 */
@Primary
@Component
public class CachingListingDirectory implements ListingDirectory {

    private static final int EVICT_ABOVE = 1000;

    private final ListingDirectory delegate;
    private final ChatProperties props;
    private final Clock clock;
    private final Map<UUID, Cached> cache = new ConcurrentHashMap<>();

    public CachingListingDirectory(MarketplaceListingClient delegate, ChatProperties props, Clock clock) {
        this.delegate = delegate;
        this.props = props;
        this.clock = clock;
    }

    @Override
    public Map<UUID, ListingInfo> findAll(Collection<UUID> listingIds) {
        Instant now = clock.instant();
        Map<UUID, ListingInfo> result = new HashMap<>();
        List<UUID> missing = new ArrayList<>();
        for (UUID id : new LinkedHashSet<>(listingIds)) {
            Cached cached = cache.get(id);
            if (cached != null && cached.expiresAt().isAfter(now)) {
                result.put(id, cached.info());
            } else {
                missing.add(id);
            }
        }
        if (!missing.isEmpty()) {
            Map<UUID, ListingInfo> fresh = delegate.findAll(missing);
            Instant expiresAt = now.plus(props.listingCacheTtl());
            fresh.forEach((id, info) -> cache.put(id, new Cached(info, expiresAt)));
            result.putAll(fresh);
            if (cache.size() > EVICT_ABOVE) {
                cache.values().removeIf(entry -> !entry.expiresAt().isAfter(now));
            }
        }
        return result;
    }

    private record Cached(ListingInfo info, Instant expiresAt) {
    }
}
