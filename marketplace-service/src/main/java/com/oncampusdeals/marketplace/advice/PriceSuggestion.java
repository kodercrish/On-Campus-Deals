package com.oncampusdeals.marketplace.advice;

import java.math.BigDecimal;

/** A suggested price and the range it is likely to fall in. */
public record PriceSuggestion(BigDecimal suggestedPrice, BigDecimal low, BigDecimal high, String modelVersion) {
}
