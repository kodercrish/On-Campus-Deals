package com.oncampusdeals.marketplace.browse;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.oncampusdeals.marketplace.common.ApiException;
import com.oncampusdeals.marketplace.integration.UserDirectory;
import com.oncampusdeals.marketplace.listing.Listing;
import com.oncampusdeals.marketplace.listing.ListingRepository;
import com.oncampusdeals.marketplace.listing.ListingStatus;
import com.oncampusdeals.marketplace.media.MediaService;

/**
 * The read side: pages that combine listings with their thumbnails and their owners' names.
 * No transaction wraps these methods on purpose, so no database connection is held
 * while we wait for auth-service.
 */
@Service
public class BrowseService {

    private static final Set<ListingStatus> VISIBLE = EnumSet.of(ListingStatus.ACTIVE, ListingStatus.SOLD);

    private final ListingSearch search;
    private final ListingRepository listings;
    private final MediaService media;
    private final UserDirectory users;

    public BrowseService(ListingSearch search, ListingRepository listings, MediaService media, UserDirectory users) {
        this.search = search;
        this.listings = listings;
        this.media = media;
        this.users = users;
    }

    public PageResponse<ListingCard> search(SearchCriteria criteria, UUID viewerId) {
        if (criteria.minPrice() != null && criteria.maxPrice() != null
                && criteria.minPrice().compareTo(criteria.maxPrice()) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PRICE_RANGE",
                    "The minimum price is higher than the maximum price");
        }
        Page<Listing> page = search.search(criteria, viewerId);
        return PageResponse.of(page, toCards(page.getContent()));
    }

    /** ACTIVE and SOLD listings can be opened by anyone; a REMOVED one is gone. */
    public ListingDetails details(UUID listingId) {
        Listing listing = listings.findById(listingId)
                .filter(found -> VISIBLE.contains(found.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found"));
        String ownerName = users.namesOf(List.of(listing.getOwnerId()))
                .getOrDefault(listing.getOwnerId(), UserDirectory.UNKNOWN_NAME);
        return new ListingDetails(listing.getId(), listing.getTitle(), listing.getDescription(), listing.getPrice(),
                listing.getCategory(), listing.getCondition(), listing.getStatus(),
                new ListingDetails.Owner(listing.getOwnerId(), ownerName),
                media.mediaOf(listing.getId()), listing.getCreatedAt(), listing.getUpdatedAt());
    }

    /** The user's own ACTIVE and SOLD listings, newest first. */
    public List<ListingCard> mine(UUID ownerId) {
        return toCards(listings.findByOwnerIdAndStatusInOrderByCreatedAtDesc(ownerId, VISIBLE));
    }

    /** For chat-service: a few facts about each listing, removed ones included. Unknown ids are skipped. */
    public List<ListingSummary> summaries(Collection<UUID> listingIds) {
        List<Listing> found = listings.findAllById(listingIds);
        Map<UUID, String> thumbnails = media.thumbnailUrls(found.stream().map(Listing::getId).toList());
        return found.stream()
                .map(l -> new ListingSummary(l.getId(), l.getOwnerId(), l.getTitle(), l.getStatus(),
                        thumbnails.get(l.getId())))
                .toList();
    }

    private List<ListingCard> toCards(List<Listing> found) {
        Map<UUID, String> thumbnails = media.thumbnailUrls(found.stream().map(Listing::getId).toList());
        Map<UUID, String> names = users.namesOf(found.stream().map(Listing::getOwnerId).distinct().toList());
        return found.stream()
                .map(l -> new ListingCard(l.getId(), l.getTitle(), l.getPrice(), l.getCategory(), l.getCondition(),
                        l.getStatus(), thumbnails.get(l.getId()), l.getOwnerId(),
                        names.getOrDefault(l.getOwnerId(), UserDirectory.UNKNOWN_NAME), l.getCreatedAt()))
                .toList();
    }
}
