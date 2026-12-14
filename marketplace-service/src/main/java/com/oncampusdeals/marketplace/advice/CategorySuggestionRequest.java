package com.oncampusdeals.marketplace.advice;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** What the sell form knows once the seller has typed a title. */
public record CategorySuggestionRequest(@NotBlank @Size(max = 120) String title, @Size(max = 4000) String description) {
}
