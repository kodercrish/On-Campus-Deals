"""Is an asking price a good deal? Compares it with what the price model says the item is worth."""

GREAT_BELOW = 0.8      # asking at most 80% of the fair price
HIGH_ABOVE = 1.3       # asking 30% or more above it


def rate(price: float, fair_price: float) -> tuple[str, float]:
    """The rating and the ratio of asking price to fair price."""
    ratio = price / fair_price
    if ratio <= GREAT_BELOW:
        return "GREAT", ratio
    if ratio >= HIGH_ABOVE:
        return "HIGH", ratio
    return "FAIR", ratio
