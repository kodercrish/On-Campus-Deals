package com.oncampusdeals.marketplace.advice;

import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What the sell form knows so far. The price is what we are asked for, so it is not here. */
public record PriceSuggestionRequest(
        @NotBlank @Size(max = 120) String title,
        @Size(max = 4000) String description,
        @NotNull Category category,
        @NotNull Condition condition) {
}
