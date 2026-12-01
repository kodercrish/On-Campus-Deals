package com.oncampusdeals.marketplace.listing;

import java.time.Clock;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.oncampusdeals.marketplace.common.ApiException;

/**
 * The write side. Each method is: load, call the listing's own method (which checks the rules), save.
 */
@Service
public class ListingService {

    private final ListingRepository listings;
    private final Clock clock;

    public ListingService(ListingRepository listings, Clock clock) {
        this.listings = listings;
        this.clock = clock;
    }

    @Transactional
    public Listing create(UUID userId, ListingRequest request) {
        return listings.save(Listing.create(userId, request.title(), request.description(), request.price(),
                request.category(), request.condition(), clock.instant()));
    }

    @Transactional
    public Listing edit(UUID listingId, UUID userId, ListingRequest request) {
        Listing listing = load(listingId);
        listing.edit(userId, request.title(), request.description(), request.price(),
                request.category(), request.condition(), clock.instant());
        return listing;
    }

    @Transactional
    public Listing markSold(UUID listingId, UUID userId) {
        Listing listing = load(listingId);
        listing.markSold(userId, clock.instant());
        return listing;
    }

    @Transactional
    public Listing relist(UUID listingId, UUID userId) {
        Listing listing = load(listingId);
        listing.relist(userId, clock.instant());
        return listing;
    }

    @Transactional
    public void remove(UUID listingId, UUID userId) {
        load(listingId).remove(userId, clock.instant());
    }

    /** Used by the media package: the listing must exist, belong to the user and be ACTIVE. */
    @Transactional(readOnly = true)
    public Listing requireEditable(UUID listingId, UUID userId) {
        Listing listing = load(listingId);
        listing.requireEditable(userId);
        return listing;
    }

    private Listing load(UUID listingId) {
        return listings.findById(listingId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found"));
    }
}
