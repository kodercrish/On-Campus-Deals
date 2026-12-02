package com.oncampusdeals.marketplace.listing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.oncampusdeals.marketplace.common.ApiException;

class ListingTest {

    private final UUID owner = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final Instant t0 = Instant.parse("2026-01-01T10:00:00Z");
    private final Instant t1 = Instant.parse("2026-01-02T10:00:00Z");

    private Listing newListing() {
        return Listing.create(owner, "  Hero cycle  ", " Barely used ", new BigDecimal("3500.00"),
                Category.CYCLES, Condition.LIKE_NEW, t0);
    }

    @Test
    void newListingIsActiveAndTidy() {
        Listing listing = newListing();

        assertThat(listing.getStatus()).isEqualTo(ListingStatus.ACTIVE);
        assertThat(listing.getOwnerId()).isEqualTo(owner);
        assertThat(listing.getTitle()).isEqualTo("Hero cycle");
        assertThat(listing.getDescription()).isEqualTo("Barely used");
        assertThat(listing.getCreatedAt()).isEqualTo(t0);
    }

    @Test
    void ownerCanEditAnActiveListing() {
        Listing listing = newListing();

        listing.edit(owner, "Hero Sprint", "New tyres", new BigDecimal("3000"), Category.SPORTS, Condition.USED, t1);

        assertThat(listing.getTitle()).isEqualTo("Hero Sprint");
        assertThat(listing.getPrice()).isEqualByComparingTo("3000");
        assertThat(listing.getCategory()).isEqualTo(Category.SPORTS);
        assertThat(listing.getUpdatedAt()).isEqualTo(t1);
        assertThat(listing.getCreatedAt()).isEqualTo(t0);
    }

    @Test
    void strangerCannotChangeAnything() {
        Listing listing = newListing();

        assertForbidden(() -> listing.edit(stranger, "x", "y", BigDecimal.ONE, Category.OTHER, Condition.NEW, t1));
        assertForbidden(() -> listing.markSold(stranger, t1));
        assertForbidden(() -> listing.remove(stranger, t1));
        assertForbidden(() -> listing.requireEditable(stranger));
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.ACTIVE);
    }

    @Test
    void soldListingCannotBeEditedUntilItIsRelisted() {
        Listing listing = newListing();
        listing.markSold(owner, t1);

        assertConflict(() -> listing.edit(owner, "x", "y", BigDecimal.ONE, Category.OTHER, Condition.NEW, t1),
                "LISTING_NOT_EDITABLE");
        assertConflict(() -> listing.requireEditable(owner), "LISTING_NOT_EDITABLE");

        listing.relist(owner, t1);
        listing.edit(owner, "x", "y", BigDecimal.ONE, Category.OTHER, Condition.NEW, t1);
        assertThat(listing.getTitle()).isEqualTo("x");
    }

    @Test
    void sellingTwiceIsRefused() {
        Listing listing = newListing();
        listing.markSold(owner, t1);

        assertConflict(() -> listing.markSold(owner, t1), "INVALID_STATUS_CHANGE");
    }

    @Test
    void relistingAnActiveListingIsRefused() {
        assertConflict(() -> newListing().relist(owner, t1), "INVALID_STATUS_CHANGE");
    }

    @Test
    void removedListingCannotChangeAnymore() {
        Listing listing = newListing();
        listing.remove(owner, t1);

        assertThat(listing.getStatus()).isEqualTo(ListingStatus.REMOVED);
        assertConflict(() -> listing.relist(owner, t1), "INVALID_STATUS_CHANGE");
        assertConflict(() -> listing.markSold(owner, t1), "INVALID_STATUS_CHANGE");
        assertConflict(() -> listing.requireEditable(owner), "LISTING_NOT_EDITABLE");
    }

    @Test
    void statusChangesUpdateTheModifiedTime() {
        Listing listing = newListing();

        listing.markSold(owner, t1);

        assertThat(listing.getUpdatedAt()).isEqualTo(t1);
    }

    private static void assertForbidden(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(e.getCode()).isEqualTo("NOT_OWNER");
                });
    }

    private static void assertConflict(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getCode()).isEqualTo(code);
                });
    }
}
