package com.oncampusdeals.marketplace.browse;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;

import org.springframework.data.jpa.domain.Specification;

import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;
import com.oncampusdeals.marketplace.listing.Listing;
import com.oncampusdeals.marketplace.listing.ListingStatus;

/**
 * One small building block per search filter. A filter that was not given returns null,
 * which Spring Data skips, so they can be chained without any if/else.
 */
final class ListingSpecifications {

    private ListingSpecifications() {
    }

    static Specification<Listing> isActive() {
        return (root, query, cb) -> cb.equal(root.get("status"), ListingStatus.ACTIVE);
    }

    static Specification<Listing> notOwnedBy(UUID viewerId) {
        return (root, query, cb) -> cb.notEqual(root.get("ownerId"), viewerId);
    }

    /** Matches the text anywhere in the title or description, ignoring case. */
    static Specification<Listing> keyword(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String pattern = "%" + escapeLike(text.strip().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern, '\\'),
                cb.like(cb.lower(root.get("description")), pattern, '\\'));
    }

    static Specification<Listing> inCategory(Category category) {
        return category == null ? null : (root, query, cb) -> cb.equal(root.get("category"), category);
    }

    static Specification<Listing> withCondition(Condition condition) {
        return condition == null ? null : (root, query, cb) -> cb.equal(root.get("condition"), condition);
    }

    static Specification<Listing> priceBetween(BigDecimal min, BigDecimal max) {
        Specification<Listing> atLeast = min == null ? null
                : (root, query, cb) -> cb.greaterThanOrEqualTo(root.<BigDecimal>get("price"), min);
        Specification<Listing> atMost = max == null ? null
                : (root, query, cb) -> cb.lessThanOrEqualTo(root.<BigDecimal>get("price"), max);
        return Specification.where(atLeast).and(atMost);
    }

    /** A typed "%" or "_" must match itself, not act as a wildcard. */
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
