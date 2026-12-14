package com.oncampusdeals.marketplace.advice;

import com.oncampusdeals.marketplace.listing.Category;

/** When available is false there is no guess to show, and the form carries on. */
public record CategorySuggestionResponse(boolean available, Category category, Double confidence) {

    public static CategorySuggestionResponse none() {
        return new CategorySuggestionResponse(false, null, null);
    }

    public static CategorySuggestionResponse of(CategoryGuess guess) {
        return new CategorySuggestionResponse(true, guess.category(), guess.confidence());
    }
}
