package com.oncampusdeals.marketplace.advice;

import com.oncampusdeals.marketplace.listing.Category;

/** The category the model thinks a listing belongs to, and how sure it is (0 to 1). */
public record CategoryGuess(Category category, double confidence, String modelVersion) {
}
