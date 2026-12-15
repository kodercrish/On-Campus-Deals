package com.oncampusdeals.marketplace.advice;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;
import com.oncampusdeals.marketplace.listing.Listing;

/**
 * Advice from the ML service. Every method answers "nothing" when the advice is not available
 * (service off, slow or down), so callers carry on without it. Advice is never required.
 */
public interface ListingAdvisor {

    Optional<PriceSuggestion> suggestPrice(String title, String description, Category category, Condition condition);

    Optional<ModerationVerdict> moderate(String title, String description);

    Optional<CategoryGuess> guessCategory(String title, String description);

    /** A rating for each listing the model could judge. Empty when there is no advice. */
    Map<UUID, Deal> rateDeals(Collection<Listing> listings);

    /** The candidates most like the target, closest first. Empty when there is no advice. */
    List<UUID> similarTo(Listing target, Collection<Listing> candidates, int limit);

    /** The candidates closest to what someone searched for (category may be null). Empty when there is no advice. */
    List<UUID> relatedTo(String searchText, Category category, Collection<Listing> candidates, int limit);
}
