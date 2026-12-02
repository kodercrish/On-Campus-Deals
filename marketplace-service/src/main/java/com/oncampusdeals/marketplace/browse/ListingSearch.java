package com.oncampusdeals.marketplace.browse;

import java.util.UUID;

import org.springframework.data.domain.Page;

import com.oncampusdeals.marketplace.listing.Listing;

/**
 * How listings are searched. Today a simple keyword match; ranked full-text search
 * can replace it by writing one more implementation.
 */
public interface ListingSearch {

    /** ACTIVE listings of other people that match the criteria. */
    Page<Listing> search(SearchCriteria criteria, UUID viewerId);
}
