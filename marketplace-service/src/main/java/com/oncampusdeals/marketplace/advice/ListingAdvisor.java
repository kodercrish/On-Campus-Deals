package com.oncampusdeals.marketplace.advice;

import java.util.Optional;

import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;

/**
 * Advice from the ML service. Both methods answer "nothing" when the advice is not available
 * (service off, slow or down), so callers carry on without it. Advice is never required.
 */
public interface ListingAdvisor {

    Optional<PriceSuggestion> suggestPrice(String title, String description, Category category, Condition condition);

    Optional<ModerationVerdict> moderate(String title, String description);
}
