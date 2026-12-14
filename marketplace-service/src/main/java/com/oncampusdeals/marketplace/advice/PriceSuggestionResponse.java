package com.oncampusdeals.marketplace.advice;

import java.math.BigDecimal;

/**
 * The answer for the sell form. When available is false there is no hint to show
 * (the ML service is off or down), and the form just carries on.
 */
public record PriceSuggestionResponse(boolean available, BigDecimal suggestedPrice, BigDecimal low, BigDecimal high) {

    public static PriceSuggestionResponse none() {
        return new PriceSuggestionResponse(false, null, null, null);
    }

    public static PriceSuggestionResponse of(PriceSuggestion suggestion) {
        return new PriceSuggestionResponse(true, suggestion.suggestedPrice(), suggestion.low(), suggestion.high());
    }
}
