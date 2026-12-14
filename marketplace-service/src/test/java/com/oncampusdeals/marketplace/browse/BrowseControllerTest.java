package com.oncampusdeals.marketplace.browse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.oncampusdeals.marketplace.common.ApiException;
import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;
import com.oncampusdeals.marketplace.listing.ListingStatus;

@WebMvcTest({ BrowseController.class, InternalListingController.class })
class BrowseControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private BrowseService service;

    private final UUID user = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-01-01T10:00:00Z");

    private ListingCard card(String title) {
        return new ListingCard(UUID.randomUUID(), title, new BigDecimal("99.50"), Category.BOOKS, Condition.USED,
                ListingStatus.ACTIVE, "https://img/1", UUID.randomUUID(), "Asha", now, null);
    }

    @Test
    void searchPassesEveryParameterOn() throws Exception {
        when(service.search(any(), eq(user))).thenReturn(new PageResponse<>(List.of(card("Physics")), 2, 10, 31, 4));

        mvc.perform(get("/api/listings").header("X-User-Id", user.toString())
                        .param("q", "physics").param("category", "BOOKS").param("condition", "USED")
                        .param("minPrice", "10").param("maxPrice", "500.5")
                        .param("sort", "price_desc").param("page", "2").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Physics"))
                .andExpect(jsonPath("$.items[0].ownerName").value("Asha"))
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.totalItems").value(31))
                .andExpect(jsonPath("$.totalPages").value(4));

        ArgumentCaptor<SearchCriteria> captured = ArgumentCaptor.forClass(SearchCriteria.class);
        verify(service).search(captured.capture(), eq(user));
        assertThat(captured.getValue()).isEqualTo(new SearchCriteria("physics", Category.BOOKS, Condition.USED,
                new BigDecimal("10"), new BigDecimal("500.5"), ListingSort.PRICE_DESC, 2, 10));
    }

    @Test
    void searchWithNoParametersUsesTheDefaults() throws Exception {
        when(service.search(any(), eq(user))).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mvc.perform(get("/api/listings").header("X-User-Id", user.toString())).andExpect(status().isOk());

        ArgumentCaptor<SearchCriteria> captured = ArgumentCaptor.forClass(SearchCriteria.class);
        verify(service).search(captured.capture(), eq(user));
        assertThat(captured.getValue()).isEqualTo(
                new SearchCriteria(null, null, null, null, null, ListingSort.NEWEST, 0, 20));
    }

    @Test
    void pageSizeIsCappedAndNegativePagesBecomeTheFirst() throws Exception {
        when(service.search(any(), eq(user))).thenReturn(new PageResponse<>(List.of(), 0, 50, 0, 0));

        mvc.perform(get("/api/listings").header("X-User-Id", user.toString())
                        .param("size", "5000").param("page", "-3"))
                .andExpect(status().isOk());

        ArgumentCaptor<SearchCriteria> captured = ArgumentCaptor.forClass(SearchCriteria.class);
        verify(service).search(captured.capture(), eq(user));
        assertThat(captured.getValue().size()).isEqualTo(50);
        assertThat(captured.getValue().page()).isZero();
    }

    @Test
    void anUnknownCategoryOrSortIsABadRequest() throws Exception {
        mvc.perform(get("/api/listings").header("X-User-Id", user.toString()).param("category", "SPACESHIPS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        mvc.perform(get("/api/listings").header("X-User-Id", user.toString()).param("sort", "random"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SORT"));
    }

    @Test
    void searchNeedsASignedInUser() throws Exception {
        mvc.perform(get("/api/listings")).andExpect(status().isUnauthorized());
    }

    @Test
    void myListingsAreNotConfusedWithAListingId() throws Exception {
        when(service.mine(user)).thenReturn(List.of(card("Mine")));

        mvc.perform(get("/api/listings/mine").header("X-User-Id", user.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Mine"));
    }

    @Test
    void detailsOfAKnownListing() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.details(id)).thenReturn(new ListingDetails(id, "Physics", "desc", new BigDecimal("99.50"),
                Category.BOOKS, Condition.USED, ListingStatus.SOLD, new ListingDetails.Owner(user, "Asha"),
                List.of(), now, now));

        mvc.perform(get("/api/listings/{id}", id).header("X-User-Id", user.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SOLD"))
                .andExpect(jsonPath("$.owner.name").value("Asha"))
                .andExpect(jsonPath("$.media").isArray());
    }

    @Test
    void detailsOfAMissingListingIs404() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.details(id)).thenThrow(
                new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found"));

        mvc.perform(get("/api/listings/{id}", id).header("X-User-Id", user.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LISTING_NOT_FOUND"));
    }

    @Test
    void chatCanLookUpManyListingsAtOnceWithoutAUser() throws Exception {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        when(service.summaries(List.of(a, b))).thenReturn(List.of(
                new ListingSummary(a, user, "Physics", ListingStatus.REMOVED, null)));

        mvc.perform(get("/internal/listings").param("ids", a + "," + b))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("REMOVED"))
                .andExpect(jsonPath("$[0].ownerId").value(user.toString()));
    }

    @Test
    void tooManyIdsAreRefused() throws Exception {
        String ids = java.util.stream.IntStream.range(0, 101)
                .mapToObj(i -> UUID.randomUUID().toString()).collect(java.util.stream.Collectors.joining(","));

        mvc.perform(get("/internal/listings").param("ids", ids))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TOO_MANY_IDS"));
    }
}
