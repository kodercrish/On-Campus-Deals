package com.oncampusdeals.chat.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.oncampusdeals.chat.chat.ListingStatus;
import com.oncampusdeals.chat.common.ChatProperties;

class CachingListingDirectoryTest {

    private final MarketplaceListingClient marketplace = mock(MarketplaceListingClient.class);
    private final TestClock clock = new TestClock();
    private final CachingListingDirectory directory = new CachingListingDirectory(marketplace,
            new ChatProperties("local", Duration.ofSeconds(15)), clock);

    private final ListingInfo physics = info("Physics book");
    private final ListingInfo lamp = info("Desk lamp");

    private static ListingInfo info(String title) {
        return new ListingInfo(UUID.randomUUID(), UUID.randomUUID(), title, ListingStatus.ACTIVE, null);
    }

    @Test
    void aListingIsOnlyAskedForOnceWithinTheTtl() {
        when(marketplace.findAll(List.of(physics.id()))).thenReturn(Map.of(physics.id(), physics));

        for (int i = 0; i < 10; i++) {
            assertThat(directory.find(physics.id())).contains(physics);
        }

        verify(marketplace, times(1)).findAll(List.of(physics.id()));
    }

    @Test
    void afterTheTtlMarketplaceIsAskedAgain() {
        ListingInfo sold = new ListingInfo(physics.id(), physics.ownerId(), "Physics book", ListingStatus.SOLD, null);
        when(marketplace.findAll(List.of(physics.id())))
                .thenReturn(Map.of(physics.id(), physics))
                .thenReturn(Map.of(physics.id(), sold));

        assertThat(directory.find(physics.id()).orElseThrow().status()).isEqualTo(ListingStatus.ACTIVE);
        clock.advance(Duration.ofSeconds(16));

        assertThat(directory.find(physics.id()).orElseThrow().status()).isEqualTo(ListingStatus.SOLD);
    }

    @Test
    void aBatchOnlyAsksForTheListingsItDoesNotKnowYet() {
        when(marketplace.findAll(List.of(physics.id()))).thenReturn(Map.of(physics.id(), physics));
        when(marketplace.findAll(List.of(lamp.id()))).thenReturn(Map.of(lamp.id(), lamp));
        directory.find(physics.id());

        Map<UUID, ListingInfo> both = directory.findAll(List.of(physics.id(), lamp.id()));

        assertThat(both).containsOnlyKeys(physics.id(), lamp.id());
        verify(marketplace, times(1)).findAll(List.of(physics.id()));
        verify(marketplace, times(1)).findAll(List.of(lamp.id()));
    }

    @Test
    void unknownListingsAreNotCachedSoTheyAreFoundOnceTheyExist() {
        UUID unknown = UUID.randomUUID();
        when(marketplace.findAll(List.of(unknown))).thenReturn(Map.of());

        assertThat(directory.find(unknown)).isEmpty();
        assertThat(directory.find(unknown)).isEmpty();

        verify(marketplace, times(2)).findAll(List.of(unknown));
    }

    @Test
    void askingForNothingCallsNothing() {
        assertThat(directory.findAll(List.of())).isEmpty();

        verify(marketplace, never()).findAll(org.mockito.ArgumentMatchers.any());
    }

    /** A clock the test can move forward. */
    private static class TestClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T10:00:00Z");

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
