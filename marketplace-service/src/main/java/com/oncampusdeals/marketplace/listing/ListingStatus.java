package com.oncampusdeals.marketplace.listing;

/**
 * Where a listing is in its life. The one place that knows which moves are allowed:
 * <pre>
 * ACTIVE  -> SOLD, REMOVED
 * SOLD    -> ACTIVE (relist), REMOVED
 * REMOVED -> nothing (final)
 * </pre>
 */
public enum ListingStatus {
    ACTIVE, SOLD, REMOVED;

    public boolean canMoveTo(ListingStatus target) {
        return switch (this) {
            case ACTIVE -> target == SOLD || target == REMOVED;
            case SOLD -> target == ACTIVE || target == REMOVED;
            case REMOVED -> false;
        };
    }
}
