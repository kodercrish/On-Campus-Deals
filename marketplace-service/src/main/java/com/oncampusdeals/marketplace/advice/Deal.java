package com.oncampusdeals.marketplace.advice;

import java.math.BigDecimal;

/** The rating of a listing's price and the fair price it was compared with. */
public record Deal(DealRating rating, BigDecimal fairPrice) {
}
