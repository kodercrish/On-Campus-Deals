package com.oncampusdeals.marketplace.media;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A photo or video of a listing. The file itself is in MinIO under {@link #getObjectKey()}. */
@Entity
@Table(name = "listing_media")
public class ListingMedia {

    @Id
    private UUID id;

    @Column(name = "listing_id")
    private UUID listingId;

    @Enumerated(EnumType.STRING)
    private MediaType type;

    @Column(name = "object_key")
    private String objectKey;

    @Column(name = "content_type")
    private String contentType;

    @Column(name = "size_bytes")
    private Long sizeBytes;

    @Enumerated(EnumType.STRING)
    private MediaStatus status;

    private int position;

    @Column(name = "created_at")
    private Instant createdAt;

    protected ListingMedia() {
        // for JPA
    }

    /** A new row for an upload that has been allowed but has not happened yet. */
    public static ListingMedia pending(UUID listingId, MediaType type, String contentType, int position, Instant now) {
        ListingMedia media = new ListingMedia();
        media.id = UUID.randomUUID();
        media.listingId = listingId;
        media.type = type;
        media.objectKey = "listings/" + listingId + "/" + media.id;
        media.contentType = contentType;
        media.status = MediaStatus.PENDING;
        media.position = position;
        media.createdAt = now;
        return media;
    }

    /** The file arrived and passed the checks; keep what MinIO says it really is. */
    public void markReady(long sizeBytes, String contentType) {
        this.sizeBytes = sizeBytes;
        this.contentType = contentType;
        this.status = MediaStatus.READY;
    }

    public UUID getId() {
        return id;
    }

    public UUID getListingId() {
        return listingId;
    }

    public MediaType getType() {
        return type;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public String getContentType() {
        return contentType;
    }

    public Long getSizeBytes() {
        return sizeBytes;
    }

    public MediaStatus getStatus() {
        return status;
    }

    public int getPosition() {
        return position;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
