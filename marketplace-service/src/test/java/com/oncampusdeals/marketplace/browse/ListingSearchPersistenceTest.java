package com.oncampusdeals.marketplace.browse;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.oncampusdeals.marketplace.EmbeddedDb;
import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;
import com.oncampusdeals.marketplace.listing.Listing;
import com.oncampusdeals.marketplace.listing.ListingRepository;
import com.oncampusdeals.marketplace.listing.ListingStatus;

/**
 * Runs the real search queries on a real PostgreSQL. It also proves that the entities match
 * the Flyway migration (Hibernate validates the schema when the context starts).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(JpaListingSearch.class)
class ListingSearchPersistenceTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        EmbeddedDb.connect(registry);
    }

    @Autowired
    private ListingRepository listings;
    @Autowired
    private JpaListingSearch search;

    private final UUID viewer = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();
    private final Instant t0 = Instant.parse("2026-01-01T10:00:00Z");

    private Listing save(UUID owner, String title, String description, String price, Category category,
            Condition condition, int dayOffset) {
        return listings.save(Listing.create(owner, title, description, new BigDecimal(price), category, condition,
                t0.plusSeconds(dayOffset * 86400L)));
    }

    private SearchCriteria criteria(String keyword, Category category, Condition condition, String min, String max,
            ListingSort sort, int page, int size) {
        return new SearchCriteria(keyword, category, condition, min == null ? null : new BigDecimal(min),
                max == null ? null : new BigDecimal(max), sort, page, size);
    }

    private SearchCriteria all() {
        return criteria(null, null, null, null, null, ListingSort.NEWEST, 0, 50);
    }

    private List<String> titles(Page<Listing> page) {
        return page.getContent().stream().map(Listing::getTitle).toList();
    }

    @Test
    void onlyActiveListingsOfOtherPeopleAreFound() {
        save(seller, "Visible", "x", "10", Category.BOOKS, Condition.NEW, 0);
        save(viewer, "Mine", "x", "10", Category.BOOKS, Condition.NEW, 1);
        Listing sold = save(seller, "Sold", "x", "10", Category.BOOKS, Condition.NEW, 2);
        sold.markSold(seller, t0);
        Listing removed = save(seller, "Removed", "x", "10", Category.BOOKS, Condition.NEW, 3);
        removed.remove(seller, t0);
        listings.flush();

        assertThat(titles(search.search(all(), viewer))).containsExactly("Visible");
    }

    @Test
    void keywordMatchesTitleOrDescriptionIgnoringCase() {
        save(seller, "Engineering Physics", "second edition", "300", Category.BOOKS, Condition.USED, 0);
        save(seller, "Desk lamp", "Works with any PHYSICS lab bench", "150", Category.ELECTRONICS, Condition.USED, 1);
        save(seller, "Bicycle", "red", "3000", Category.CYCLES, Condition.USED, 2);

        Page<Listing> found = search.search(criteria("physics", null, null, null, null, ListingSort.NEWEST, 0, 50), viewer);

        assertThat(titles(found)).containsExactly("Desk lamp", "Engineering Physics");
    }

    @Test
    void percentAndUnderscoreInTheKeywordAreNotWildcards() {
        save(seller, "100% cotton shirt", "x", "200", Category.CLOTHING, Condition.NEW, 0);
        save(seller, "Plain shirt", "x", "200", Category.CLOTHING, Condition.NEW, 1);
        save(seller, "snake_case notes", "x", "20", Category.BOOKS, Condition.USED, 2);
        save(seller, "snakeXcase notes", "x", "20", Category.BOOKS, Condition.USED, 3);

        assertThat(titles(search.search(criteria("100%", null, null, null, null, ListingSort.NEWEST, 0, 50), viewer)))
                .containsExactly("100% cotton shirt");
        assertThat(titles(search.search(criteria("snake_case", null, null, null, null, ListingSort.NEWEST, 0, 50), viewer)))
                .containsExactly("snake_case notes");
    }

    @Test
    void filtersCombine() {
        save(seller, "Cheap used book", "x", "50", Category.BOOKS, Condition.USED, 0);
        save(seller, "Pricey used book", "x", "900", Category.BOOKS, Condition.USED, 1);
        save(seller, "Cheap new book", "x", "60", Category.BOOKS, Condition.NEW, 2);
        save(seller, "Cheap used lamp", "x", "70", Category.ELECTRONICS, Condition.USED, 3);

        Page<Listing> found = search.search(
                criteria(null, Category.BOOKS, Condition.USED, null, "100", ListingSort.NEWEST, 0, 50), viewer);

        assertThat(titles(found)).containsExactly("Cheap used book");
    }

    @Test
    void priceRangeIncludesBothEnds() {
        save(seller, "At 100", "x", "100", Category.OTHER, Condition.NEW, 0);
        save(seller, "At 200", "x", "200", Category.OTHER, Condition.NEW, 1);
        save(seller, "At 300", "x", "300", Category.OTHER, Condition.NEW, 2);

        Page<Listing> found = search.search(
                criteria(null, null, null, "100", "200", ListingSort.PRICE_ASC, 0, 50), viewer);

        assertThat(titles(found)).containsExactly("At 100", "At 200");
    }

    @Test
    void sortingByPriceAndByNewest() {
        save(seller, "Middle", "x", "200", Category.OTHER, Condition.NEW, 1);
        save(seller, "Cheapest", "x", "100", Category.OTHER, Condition.NEW, 2);
        save(seller, "Dearest", "x", "300", Category.OTHER, Condition.NEW, 0);

        assertThat(titles(search.search(criteria(null, null, null, null, null, ListingSort.PRICE_ASC, 0, 50), viewer)))
                .containsExactly("Cheapest", "Middle", "Dearest");
        assertThat(titles(search.search(criteria(null, null, null, null, null, ListingSort.PRICE_DESC, 0, 50), viewer)))
                .containsExactly("Dearest", "Middle", "Cheapest");
        assertThat(titles(search.search(all(), viewer))).containsExactly("Cheapest", "Middle", "Dearest");
    }

    @Test
    void resultsComeInPages() {
        for (int i = 0; i < 5; i++) {
            save(seller, "Item " + i, "x", "10", Category.OTHER, Condition.NEW, i);
        }

        Page<Listing> second = search.search(criteria(null, null, null, null, null, ListingSort.NEWEST, 1, 2), viewer);

        assertThat(second.getTotalElements()).isEqualTo(5);
        assertThat(second.getTotalPages()).isEqualTo(3);
        assertThat(titles(second)).containsExactly("Item 2", "Item 1");
    }

    @Test
    void myListingsAreActiveAndSoldNewestFirst() {
        save(viewer, "Older active", "x", "10", Category.OTHER, Condition.NEW, 0);
        Listing sold = save(viewer, "Newer sold", "x", "10", Category.OTHER, Condition.NEW, 1);
        sold.markSold(viewer, t0);
        Listing removed = save(viewer, "Removed", "x", "10", Category.OTHER, Condition.NEW, 2);
        removed.remove(viewer, t0);
        save(seller, "Someone else's", "x", "10", Category.OTHER, Condition.NEW, 3);
        listings.flush();

        List<Listing> mine = listings.findByOwnerIdAndStatusInOrderByCreatedAtDesc(viewer,
                Set.of(ListingStatus.ACTIVE, ListingStatus.SOLD));

        assertThat(mine).extracting(Listing::getTitle).containsExactly("Newer sold", "Older active");
    }

    @Test
    void everythingSurvivesTheRoundTripToTheDatabase() {
        Listing saved = save(seller, "Round trip", "desc", "1234.50", Category.STATIONERY, Condition.LIKE_NEW, 0);
        listings.flush();

        Listing loaded = listings.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getPrice()).isEqualByComparingTo("1234.50");
        assertThat(loaded.getCategory()).isEqualTo(Category.STATIONERY);
        assertThat(loaded.getCondition()).isEqualTo(Condition.LIKE_NEW);
        assertThat(loaded.getStatus()).isEqualTo(ListingStatus.ACTIVE);
        assertThat(loaded.getCreatedAt()).isEqualTo(t0);
    }
}
