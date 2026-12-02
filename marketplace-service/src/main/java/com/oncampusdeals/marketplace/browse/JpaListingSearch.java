package com.oncampusdeals.marketplace.browse;

import static com.oncampusdeals.marketplace.browse.ListingSpecifications.inCategory;
import static com.oncampusdeals.marketplace.browse.ListingSpecifications.isActive;
import static com.oncampusdeals.marketplace.browse.ListingSpecifications.keyword;
import static com.oncampusdeals.marketplace.browse.ListingSpecifications.notOwnedBy;
import static com.oncampusdeals.marketplace.browse.ListingSpecifications.priceBetween;
import static com.oncampusdeals.marketplace.browse.ListingSpecifications.withCondition;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import com.oncampusdeals.marketplace.listing.Listing;
import com.oncampusdeals.marketplace.listing.ListingRepository;

/** Keyword search with a LIKE match, done by the database. */
@Component
public class JpaListingSearch implements ListingSearch {

    private final ListingRepository listings;

    public JpaListingSearch(ListingRepository listings) {
        this.listings = listings;
    }

    @Override
    public Page<Listing> search(SearchCriteria criteria, UUID viewerId) {
        Specification<Listing> filters = Specification.where(isActive())
                .and(notOwnedBy(viewerId))
                .and(keyword(criteria.keyword()))
                .and(inCategory(criteria.category()))
                .and(withCondition(criteria.condition()))
                .and(priceBetween(criteria.minPrice(), criteria.maxPrice()));
        return listings.findAll(filters,
                PageRequest.of(criteria.page(), criteria.size(), criteria.sort().toSort()));
    }
}
