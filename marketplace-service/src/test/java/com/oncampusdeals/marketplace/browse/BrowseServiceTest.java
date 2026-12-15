package com.oncampusdeals.marketplace.browse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import com.oncampusdeals.marketplace.advice.Deal;
import com.oncampusdeals.marketplace.advice.DealRating;
import com.oncampusdeals.marketplace.advice.ListingAdvisor;
import com.oncampusdeals.marketplace.common.ApiException;
import com.oncampusdeals.marketplace.integration.UserDirectory;
import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;
import com.oncampusdeals.marketplace.listing.Listing;
import com.oncampusdeals.marketplace.listing.ListingRepository;
import com.oncampusdeals.marketplace.listing.ListingStatus;
import com.oncampusdeals.marketplace.media.MediaService;
import com.oncampusdeals.marketplace.media.MediaType;
import com.oncampusdeals.marketplace.media.MediaView;

class BrowseServiceTest {

    private final ListingSearch search = mock(ListingSearch.class);
    private final ListingRepository listings = mock(ListingRepository.class);
    private final MediaService media = mock(MediaService.class);
    private final UserDirectory users = mock(UserDirectory.class);
    private final ListingAdvisor advisor = mock(ListingAdvisor.class);
    private final BrowseService service = new BrowseService(search, listings, media, users, advisor);

    private final UUID viewer = UUID.randomUUID();
    private final UUID asha = UUID.randomUUID();
    private final UUID ben = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-01-01T10:00:00Z");

    private Listing listing(UUID owner, String title) {
        return Listing.create(owner, title, "description", new BigDecimal("100"), Category.BOOKS, Condition.USED, now);
    }

    private SearchCriteria criteria(BigDecimal min, BigDecimal max) {
        return new SearchCriteria(null, null, null, min, max, ListingSort.NEWEST, 0, 20);
    }

    @Test
    void searchResultsCarryThumbnailAndOwnerName() {
        Listing book = listing(asha, "Physics book");
        Listing lamp = listing(ben, "Desk lamp");
        SearchCriteria criteria = criteria(null, null);
        when(search.search(criteria, viewer)).thenReturn(new PageImpl<>(List.of(book, lamp), PageRequest.of(0, 20), 2));
        when(media.thumbnailUrls(List.of(book.getId(), lamp.getId()))).thenReturn(Map.of(book.getId(), "https://img/book"));
        when(users.namesOf(List.of(asha, ben))).thenReturn(Map.of(asha, "Asha", ben, "Ben"));

        PageResponse<ListingCard> page = service.search(criteria, viewer);

        assertThat(page.totalItems()).isEqualTo(2);
        assertThat(page.items()).extracting(ListingCard::title).containsExactly("Physics book", "Desk lamp");
        assertThat(page.items()).extracting(ListingCard::ownerName).containsExactly("Asha", "Ben");
        assertThat(page.items().get(0).thumbnailUrl()).isEqualTo("https://img/book");
        assertThat(page.items().get(1).thumbnailUrl()).isNull();
    }

    @Test
    void ownerNameFallsBackWhenAuthServiceCouldNotAnswer() {
        Listing book = listing(asha, "Physics book");
        SearchCriteria criteria = criteria(null, null);
        when(search.search(criteria, viewer)).thenReturn(new PageImpl<>(List.of(book), PageRequest.of(0, 20), 1));
        when(media.thumbnailUrls(any())).thenReturn(Map.of());
        when(users.namesOf(any())).thenReturn(Map.of());

        PageResponse<ListingCard> page = service.search(criteria, viewer);

        assertThat(page.items().get(0).ownerName()).isEqualTo("Campus user");
    }

    @Test
    void ownersAreLookedUpOnceEvenIfTheySellManyThings() {
        Listing first = listing(asha, "One");
        Listing second = listing(asha, "Two");
        SearchCriteria criteria = criteria(null, null);
        when(search.search(criteria, viewer)).thenReturn(new PageImpl<>(List.of(first, second), PageRequest.of(0, 20), 2));
        when(media.thumbnailUrls(any())).thenReturn(Map.of());
        when(users.namesOf(List.of(asha))).thenReturn(Map.of(asha, "Asha"));

        service.search(criteria, viewer);

        verify(users).namesOf(List.of(asha));
    }

    @Test
    void minimumPriceAboveMaximumIsRefusedBeforeSearching() {
        assertThatThrownBy(() -> service.search(criteria(new BigDecimal("500"), new BigDecimal("100")), viewer))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getCode()).isEqualTo("INVALID_PRICE_RANGE");
                });
        verify(search, never()).search(any(), any());
    }

    @Test
    void detailsShowOwnerAndMedia() {
        Listing book = listing(asha, "Physics book");
        MediaView photo = new MediaView(UUID.randomUUID(), MediaType.IMAGE, "https://img/1", 0);
        when(listings.findById(book.getId())).thenReturn(Optional.of(book));
        when(users.namesOf(List.of(asha))).thenReturn(Map.of(asha, "Asha"));
        when(media.mediaOf(book.getId())).thenReturn(List.of(photo));

        ListingDetails details = service.details(book.getId());

        assertThat(details.title()).isEqualTo("Physics book");
        assertThat(details.owner()).isEqualTo(new ListingDetails.Owner(asha, "Asha"));
        assertThat(details.media()).containsExactly(photo);
    }

    @Test
    void soldListingsCanStillBeOpened() {
        Listing book = listing(asha, "Physics book");
        book.markSold(asha, now);
        when(listings.findById(book.getId())).thenReturn(Optional.of(book));
        when(users.namesOf(any())).thenReturn(Map.of());
        when(media.mediaOf(book.getId())).thenReturn(List.of());

        assertThat(service.details(book.getId()).status()).isEqualTo(ListingStatus.SOLD);
    }

    @Test
    void removedOrMissingListingsAreNotFound() {
        Listing gone = listing(asha, "Old");
        gone.remove(asha, now);
        UUID missing = UUID.randomUUID();
        when(listings.findById(gone.getId())).thenReturn(Optional.of(gone));
        when(listings.findById(missing)).thenReturn(Optional.empty());

        for (UUID id : List.of(gone.getId(), missing)) {
            assertThatThrownBy(() -> service.details(id))
                    .isInstanceOfSatisfying(ApiException.class, e -> {
                        assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                        assertThat(e.getCode()).isEqualTo("LISTING_NOT_FOUND");
                    });
        }
    }

    @Test
    void myListingsAreOnlyActiveAndSold() {
        Listing active = listing(viewer, "Active");
        when(listings.findByOwnerIdAndStatusInOrderByCreatedAtDesc(viewer,
                Set.of(ListingStatus.ACTIVE, ListingStatus.SOLD))).thenReturn(List.of(active));
        when(media.thumbnailUrls(any())).thenReturn(Map.of());
        when(users.namesOf(any())).thenReturn(Map.of(viewer, "Me"));

        List<ListingCard> mine = service.mine(viewer);

        assertThat(mine).extracting(ListingCard::title).containsExactly("Active");
    }

    @Test
    void summariesForChatIncludeRemovedListings() {
        Listing gone = listing(asha, "Old");
        gone.remove(asha, now);
        UUID unknown = UUID.randomUUID();
        when(listings.findAllById(List.of(gone.getId(), unknown))).thenReturn(List.of(gone));
        when(media.thumbnailUrls(List.of(gone.getId()))).thenReturn(Map.of(gone.getId(), "https://img/old"));

        List<ListingSummary> summaries = service.summaries(List.of(gone.getId(), unknown));

        assertThat(summaries).containsExactly(
                new ListingSummary(gone.getId(), asha, "Old", ListingStatus.REMOVED, "https://img/old"));
    }

    @Test
    void searchResultsCarryTheDealRatingWhenTheModelHasOne() {
        Listing book = listing(asha, "Physics book");
        Listing lamp = listing(ben, "Desk lamp");
        SearchCriteria criteria = criteria(null, null);
        when(search.search(criteria, viewer)).thenReturn(new PageImpl<>(List.of(book, lamp), PageRequest.of(0, 20), 2));
        when(media.thumbnailUrls(any())).thenReturn(Map.of());
        when(users.namesOf(any())).thenReturn(Map.of());
        Deal great = new Deal(DealRating.GREAT, new BigDecimal("300"));
        when(advisor.rateDeals(List.of(book, lamp))).thenReturn(Map.of(book.getId(), great));

        PageResponse<ListingCard> page = service.search(criteria, viewer);

        assertThat(page.items().get(0).deal()).isEqualTo(great);
        assertThat(page.items().get(1).deal()).isNull();
    }

    @Test
    void topDealsAreTheGreatOnesOfOtherStudentsBestFirst() {
        Listing mine = listing(viewer, "My own bargain");
        Listing cheap = Listing.create(asha, "Cheap", "d", new BigDecimal("100"), Category.BOOKS, Condition.USED, now);
        Listing cheaper = Listing.create(ben, "Cheaper", "d", new BigDecimal("50"), Category.BOOKS, Condition.USED, now);
        Listing fair = listing(ben, "Fair");
        when(listings.findByStatus(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(mine, cheap, cheaper, fair)));
        when(media.thumbnailUrls(any())).thenReturn(Map.of());
        when(users.namesOf(any())).thenReturn(Map.of());
        BigDecimal fairPrice = new BigDecimal("200");
        when(advisor.rateDeals(List.of(cheap, cheaper, fair))).thenReturn(Map.of(
                cheap.getId(), new Deal(DealRating.GREAT, fairPrice), cheaper.getId(), new Deal(DealRating.GREAT, fairPrice),
                fair.getId(), new Deal(DealRating.FAIR, fairPrice)));

        List<ListingCard> deals = service.topDeals(viewer, 8);

        assertThat(deals).extracting(ListingCard::title).containsExactly("Cheaper", "Cheap");
    }

    @Test
    void insightsGiveTheDealAndTheSimilarListingsInTheOrderOfTheModel() {
        Listing target = listing(asha, "Hero cycle");
        Listing near = listing(ben, "Ladies cycle");
        Listing far = listing(ben, "Mountain bike");
        Listing other = listing(ben, "Lamp");
        when(listings.findById(target.getId())).thenReturn(Optional.of(target));
        when(listings.findByStatus(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(target, far, near, other)));
        Deal deal = new Deal(DealRating.FAIR, new BigDecimal("100"));
        when(advisor.rateDeals(List.of(target))).thenReturn(Map.of(target.getId(), deal));
        when(advisor.similarTo(any(), any(), eq(6))).thenReturn(List.of(near.getId(), far.getId()));
        when(media.thumbnailUrls(any())).thenReturn(Map.of());
        when(users.namesOf(any())).thenReturn(Map.of());

        ListingInsights insights = service.insights(target.getId());

        assertThat(insights.deal()).isEqualTo(deal);
        assertThat(insights.similar()).extracting(ListingCard::title).containsExactly("Ladies cycle", "Mountain bike");
    }

    @Test
    void insightsAreEmptyWhenThereIsNoAdviceButTheListingStillOpens() {
        Listing target = listing(asha, "Hero cycle");
        when(listings.findById(target.getId())).thenReturn(Optional.of(target));
        when(listings.findByStatus(any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(target)));
        when(advisor.rateDeals(any())).thenReturn(Map.of());
        when(advisor.similarTo(any(), any(), anyInt())).thenReturn(List.of());

        ListingInsights insights = service.insights(target.getId());

        assertThat(insights.deal()).isNull();
        assertThat(insights.similar()).isEmpty();
    }

    @Test
    void insightsOfAMissingListingAreNotFound() {
        when(listings.findById(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.insights(UUID.randomUUID()))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void relatedListingsForASearchLeaveOutMyOwnAndKeepTheModelsOrder() {
        Listing mine = listing(viewer, "My cycle lock");
        Listing lock = listing(asha, "Cycle lock");
        Listing pump = listing(ben, "Cycle pump");
        when(listings.findByStatus(any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(mine, lock, pump)));
        when(advisor.relatedTo(eq("hero cycle"), any(), eq(List.of(lock, pump)), eq(8))).thenReturn(List.of(pump.getId(), lock.getId()));
        when(advisor.rateDeals(any())).thenReturn(Map.of());
        when(media.thumbnailUrls(any())).thenReturn(Map.of());
        when(users.namesOf(any())).thenReturn(Map.of());

        List<ListingCard> related = service.related("  hero cycle ", null, viewer, 8);

        assertThat(related).extracting(ListingCard::title).containsExactly("Cycle pump", "Cycle lock");
    }

    @Test
    void anEmptySearchHasNothingRelated() {
        assertThat(service.related("  ", null, viewer, 8)).isEmpty();
        verify(advisor, never()).relatedTo(any(), any(), any(), anyInt());
    }
}
