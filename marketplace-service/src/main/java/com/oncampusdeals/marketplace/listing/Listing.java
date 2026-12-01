package com.oncampusdeals.marketplace.listing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;

import com.oncampusdeals.marketplace.common.ApiException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A thing for sale. It guards its own rules (who may change it, and which status changes are
 * allowed), so there is no setStatus() and no way to put it into an invalid state.
 */
@Entity
@Table(name = "listings")
public class Listing {

    @Id
    private UUID id;

    @Column(name = "owner_id")
    private UUID ownerId;

    private String title;
    private String description;
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    private Category category;

    @Enumerated(EnumType.STRING)
    private Condition condition;

    @Enumerated(EnumType.STRING)
    private ListingStatus status;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Listing() {
        // for JPA
    }

    public static Listing create(UUID ownerId, String title, String description, BigDecimal price,
            Category category, Condition condition, Instant now) {
        Listing listing = new Listing();
        listing.id = UUID.randomUUID();
        listing.ownerId = ownerId;
        listing.status = ListingStatus.ACTIVE;
        listing.createdAt = now;
        listing.fill(title, description, price, category, condition, now);
        return listing;
    }

    /** Only the owner, and only while the listing is ACTIVE. */
    public void edit(UUID userId, String title, String description, BigDecimal price,
            Category category, Condition condition, Instant now) {
        requireEditable(userId);
        fill(title, description, price, category, condition, now);
    }

    public void markSold(UUID userId, Instant now) {
        moveTo(ListingStatus.SOLD, userId, now);
    }

    /** The deal fell through: SOLD becomes ACTIVE again. */
    public void relist(UUID userId, Instant now) {
        moveTo(ListingStatus.ACTIVE, userId, now);
    }

    /** Soft delete: the row stays, but the listing is gone for good. */
    public void remove(UUID userId, Instant now) {
        moveTo(ListingStatus.REMOVED, userId, now);
    }

    public void requireOwner(UUID userId) {
        if (!ownerId.equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_OWNER", "Only the owner can do this");
        }
    }

    /** For changes to the listing or its media: the owner, and the listing must be ACTIVE. */
    public void requireEditable(UUID userId) {
        requireOwner(userId);
        if (status != ListingStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "LISTING_NOT_EDITABLE",
                    "Only an active listing can be changed. Relist it first.");
        }
    }

    private void moveTo(ListingStatus target, UUID userId, Instant now) {
        requireOwner(userId);
        if (!status.canMoveTo(target)) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATUS_CHANGE",
                    "A " + status + " listing cannot become " + target);
        }
        status = target;
        updatedAt = now;
    }

    private void fill(String title, String description, BigDecimal price, Category category,
            Condition condition, Instant now) {
        this.title = title.strip();
        this.description = description.strip();
        this.price = price;
        this.category = category;
        this.condition = condition;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public Category getCategory() {
        return category;
    }

    public Condition getCondition() {
        return condition;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
