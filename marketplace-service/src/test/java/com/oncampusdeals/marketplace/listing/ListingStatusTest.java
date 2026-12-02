package com.oncampusdeals.marketplace.listing;

import static com.oncampusdeals.marketplace.listing.ListingStatus.ACTIVE;
import static com.oncampusdeals.marketplace.listing.ListingStatus.REMOVED;
import static com.oncampusdeals.marketplace.listing.ListingStatus.SOLD;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ListingStatusTest {

    @Test
    void activeCanBeSoldOrRemoved() {
        assertThat(ACTIVE.canMoveTo(SOLD)).isTrue();
        assertThat(ACTIVE.canMoveTo(REMOVED)).isTrue();
        assertThat(ACTIVE.canMoveTo(ACTIVE)).isFalse();
    }

    @Test
    void soldCanBeRelistedOrRemoved() {
        assertThat(SOLD.canMoveTo(ACTIVE)).isTrue();
        assertThat(SOLD.canMoveTo(REMOVED)).isTrue();
        assertThat(SOLD.canMoveTo(SOLD)).isFalse();
    }

    @Test
    void removedIsFinal() {
        for (ListingStatus target : ListingStatus.values()) {
            assertThat(REMOVED.canMoveTo(target)).isFalse();
        }
    }
}
