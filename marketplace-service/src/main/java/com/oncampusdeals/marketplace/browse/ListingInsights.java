package com.oncampusdeals.marketplace.browse;

import java.util.List;

import com.oncampusdeals.marketplace.advice.Deal;

/** What the ML service has to say about one listing: is the price fair, and what else is like it. Both can be empty. */
public record ListingInsights(Deal deal, List<ListingCard> similar) {
}
