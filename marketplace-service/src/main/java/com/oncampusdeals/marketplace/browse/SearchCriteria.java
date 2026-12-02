package com.oncampusdeals.marketplace.browse;

import java.math.BigDecimal;

import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;

/** What the user typed and picked on the browse page. Anything left null is not filtered on. */
public record SearchCriteria(
        String keyword,
        Category category,
        Condition condition,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        ListingSort sort,
        int page,
        int size) {
}
