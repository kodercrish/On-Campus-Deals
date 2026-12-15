package com.oncampusdeals.marketplace.browse;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.oncampusdeals.marketplace.advice.Deal;
import com.oncampusdeals.marketplace.advice.DealRating;
import com.oncampusdeals.marketplace.advice.ListingAdvisor;
import com.oncampusdeals.marketplace.common.ApiException;
import com.oncampusdeals.marketplace.integration.UserDirectory;
import com.oncampusdeals.marketplace.listing.Category;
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
    private static final int CANDIDATE_POOL = 300;   // newest listings looked through for "similar" and "deals"
    private static final int SIMILAR_COUNT = 6;

    private final ListingSearch search;
    private final ListingRepository listings;
    private final MediaService media;
    private final UserDirectory users;
    private final ListingAdvisor advisor;

    public BrowseService(ListingSearch search, ListingRepository listings, MediaService media, UserDirectory users,
            ListingAdvisor advisor) {
        this.search = search;
        this.listings = listings;
        this.media = media;
        this.users = users;
        this.advisor = advisor;
    }

    public PageResponse<ListingCard> search(SearchCriteria criteria, UUID viewerId) {
        if (criteria.minPrice() != null && criteria.maxPrice() != null
                && criteria.minPrice().compareTo(criteria.maxPrice()) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PRICE_RANGE",
                    "The minimum price is higher than the maximum price");
        }
        Page<Listing> page = search.search(criteria, viewerId);
        return PageResponse.of(page, toCards(page.getContent(), advisor.rateDeals(page.getContent())));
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
        return toCards(listings.findByOwnerIdAndStatusInOrderByCreatedAtDesc(ownerId, VISIBLE), Map.of());
    }

    /** Listings of other students that the model thinks are priced well below what they are worth. */
    public List<ListingCard> topDeals(UUID viewerId, int limit) {
        List<Listing> recent = recentActive().stream().filter(l -> !l.getOwnerId().equals(viewerId)).limit(60).toList();
        Map<UUID, Deal> deals = advisor.rateDeals(recent);
        List<Listing> great = recent.stream()
                .filter(l -> deals.containsKey(l.getId()) && deals.get(l.getId()).rating() == DealRating.GREAT)
                .sorted(Comparator.comparingDouble(l -> discount(l, deals.get(l.getId()))))
                .limit(limit)
                .toList();
        return toCards(great, deals);
    }

    /** Is this listing priced fairly, and which other listings are like it? Either can come back empty. */
    public ListingInsights insights(UUID listingId) {
        Listing listing = listings.findById(listingId)
                .filter(found -> VISIBLE.contains(found.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found"));
        Deal deal = advisor.rateDeals(List.of(listing)).get(listing.getId());

        List<Listing> candidates = new ArrayList<>(recentActive());
        candidates.removeIf(c -> c.getId().equals(listing.getId()));
        Map<UUID, Listing> byId = candidates.stream().collect(Collectors.toMap(Listing::getId, c -> c));
        List<Listing> similar = advisor.similarTo(listing, candidates, SIMILAR_COUNT).stream()
                .map(byId::get).filter(Objects::nonNull).toList();
        return new ListingInsights(deal, toCards(similar, advisor.rateDeals(similar)));
    }

    /**
     * For a search: other listings that are about the same thing even if they do not contain the words,
     * like a cycle lock for "hero cycle". The caller leaves out the ones the search already shows.
     */
    public List<ListingCard> related(String searchText, Category category, UUID viewerId, int limit) {
        if (searchText == null || searchText.isBlank()) {
            return List.of();
        }
        List<Listing> candidates = recentActive().stream().filter(l -> !l.getOwnerId().equals(viewerId)).toList();
        Map<UUID, Listing> byId = candidates.stream().collect(Collectors.toMap(Listing::getId, l -> l));
        List<Listing> related = advisor.relatedTo(searchText.trim(), category, candidates, limit).stream()
                .map(byId::get).filter(Objects::nonNull).toList();
        return toCards(related, advisor.rateDeals(related));
    }

    private List<Listing> recentActive() {
        return listings.findByStatus(ListingStatus.ACTIVE,
                PageRequest.of(0, CANDIDATE_POOL, Sort.by(Sort.Direction.DESC, "createdAt"))).getContent();
    }

    /** Asking price as a share of the fair price: the smaller, the better the deal. */
    private static double discount(Listing listing, Deal deal) {
        return listing.getPrice().doubleValue() / deal.fairPrice().doubleValue();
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

    private List<ListingCard> toCards(List<Listing> found, Map<UUID, Deal> deals) {
        Map<UUID, String> thumbnails = media.thumbnailUrls(found.stream().map(Listing::getId).toList());
        Map<UUID, String> names = users.namesOf(found.stream().map(Listing::getOwnerId).distinct().toList());
        return found.stream()
                .map(l -> new ListingCard(l.getId(), l.getTitle(), l.getPrice(), l.getCategory(), l.getCondition(),
                        l.getStatus(), thumbnails.get(l.getId()), l.getOwnerId(),
                        names.getOrDefault(l.getOwnerId(), UserDirectory.UNKNOWN_NAME), l.getCreatedAt(),
                        deals.get(l.getId())))
                .toList();
    }
}
