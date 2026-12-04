package com.oncampusdeals.marketplace.media;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.oncampusdeals.marketplace.EmbeddedDb;
import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;
import com.oncampusdeals.marketplace.listing.Listing;
import com.oncampusdeals.marketplace.listing.ListingRepository;

/** The media queries on a real PostgreSQL. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MediaRepositoryPersistenceTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        EmbeddedDb.connect(registry);
    }

    @Autowired
    private MediaRepository media;
    @Autowired
    private ListingRepository listings;

    private final Instant now = Instant.parse("2026-01-01T10:00:00Z");

    /** Media rows point at a listing, so one has to exist. */
    private UUID newListing() {
        return listings.saveAndFlush(Listing.create(UUID.randomUUID(), "Thing", "x", java.math.BigDecimal.TEN,
                Category.OTHER, Condition.NEW, now)).getId();
    }

    private ListingMedia save(UUID listingId, MediaType type, int position, Instant created, boolean ready) {
        ListingMedia row = ListingMedia.pending(listingId, type, type == MediaType.IMAGE ? "image/png" : "video/mp4",
                position, created);
        if (ready) {
            row.markReady(1000, row.getContentType());
        }
        return media.saveAndFlush(row);
    }

    @Test
    void finishedFilesAndFreshPermitsCountAgainstTheLimitButStaleOnesDoNot() {
        UUID listing = newListing();
        Instant permitsSince = now.minusSeconds(600);
        save(listing, MediaType.IMAGE, 0, now.minusSeconds(86400), true);    // finished long ago: counts
        save(listing, MediaType.IMAGE, 1, now.minusSeconds(60), false);      // permit still valid: counts
        save(listing, MediaType.IMAGE, 2, now.minusSeconds(3600), false);    // abandoned: does not count
        save(listing, MediaType.VIDEO, 3, now.minusSeconds(60), true);       // other type: does not count here

        long used = media.countUsedSlots(listing, MediaType.IMAGE, MediaStatus.READY, permitsSince);

        assertThat(used).isEqualTo(2);
    }

    @Test
    void nextPositionStartsAtZeroAndGrows() {
        UUID listing = newListing();
        assertThat(media.maxPosition(listing)).isEqualTo(-1);

        save(listing, MediaType.IMAGE, 0, now, true);
        save(listing, MediaType.IMAGE, 4, now, true);

        assertThat(media.maxPosition(listing)).isEqualTo(4);
    }

    @Test
    void readyFilesComeBackInPositionOrderWithoutThePendingOnes() {
        UUID listing = newListing();
        ListingMedia second = save(listing, MediaType.IMAGE, 2, now, true);
        ListingMedia first = save(listing, MediaType.IMAGE, 1, now, true);
        save(listing, MediaType.IMAGE, 3, now, false);

        List<ListingMedia> ready = media.findByListingIdAndStatusOrderByPositionAsc(listing, MediaStatus.READY);

        assertThat(ready).extracting(ListingMedia::getId).containsExactly(first.getId(), second.getId());
    }

    @Test
    void filesOfManyListingsCanBeLoadedInOneQuery() {
        UUID a = newListing();
        UUID b = newListing();
        UUID c = newListing();
        save(a, MediaType.IMAGE, 0, now, true);
        save(b, MediaType.IMAGE, 0, now, true);
        save(c, MediaType.IMAGE, 0, now, true);

        List<ListingMedia> found = media.findByListingIdInAndStatusOrderByPositionAsc(List.of(a, b), MediaStatus.READY);

        assertThat(found).extracting(ListingMedia::getListingId).containsExactlyInAnyOrder(a, b);
    }

    @Test
    void staleUploadsAreFoundForCleanup() {
        UUID listing = newListing();
        ListingMedia stale = save(listing, MediaType.IMAGE, 0, now.minusSeconds(7200), false);
        save(listing, MediaType.IMAGE, 1, now.minusSeconds(60), false);       // too new
        save(listing, MediaType.IMAGE, 2, now.minusSeconds(7200), true);      // old but finished

        List<ListingMedia> found = media.findByStatusAndCreatedAtBefore(MediaStatus.PENDING, now.minusSeconds(3600));

        assertThat(found).extracting(ListingMedia::getId).containsExactly(stale.getId());
    }

    @Test
    void aFileIsOnlyFoundThroughItsOwnListing() {
        UUID listing = newListing();
        UUID other = newListing();
        ListingMedia row = save(listing, MediaType.IMAGE, 0, now, true);

        assertThat(media.findByIdAndListingId(row.getId(), listing)).isPresent();
        assertThat(media.findByIdAndListingId(row.getId(), other)).isEmpty();
    }
}
