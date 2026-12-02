package com.oncampusdeals.marketplace.media;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.oncampusdeals.marketplace.common.ApiException;
import com.oncampusdeals.marketplace.listing.ListingService;
import com.oncampusdeals.marketplace.media.MediaStorage.StoredObject;

/**
 * Photos and videos. An upload has three steps (see docs/software design/marketplace-service):
 * a permit, the browser sending the file to storage, and a confirm that checks what arrived.
 */
@Service
public class MediaService {

    private static final Duration UPLOAD_PERMIT = Duration.ofMinutes(10);
    private static final Duration VIEW_URL = Duration.ofHours(1);

    private final MediaRepository media;
    private final MediaPolicyRegistry policies;
    private final MediaStorage storage;
    private final ListingService listings;
    private final Clock clock;

    public MediaService(MediaRepository media, MediaPolicyRegistry policies, MediaStorage storage,
            ListingService listings, Clock clock) {
        this.media = media;
        this.policies = policies;
        this.storage = storage;
        this.listings = listings;
        this.clock = clock;
    }

    /** Step 1: check the owner, the listing status and the rules, then hand out an upload URL. */
    public UploadPermit requestUpload(UUID listingId, UUID userId, MediaRequest request) {
        listings.requireEditable(listingId, userId);
        MediaPolicy policy = policies.get(request.type());
        String contentType = normalize(request.contentType());
        policy.validate(contentType, request.sizeBytes());

        Instant now = clock.instant();
        long used = media.countUsedSlots(listingId, request.type(), MediaStatus.READY, now.minus(UPLOAD_PERMIT));
        if (used >= policy.maxPerListing()) {
            throw new ApiException(HttpStatus.CONFLICT, "MEDIA_LIMIT_REACHED",
                    "A listing can have at most " + policy.maxPerListing() + " "
                            + request.type().name().toLowerCase(Locale.ROOT) + "(s)");
        }

        ListingMedia row = media.save(ListingMedia.pending(listingId, request.type(), contentType,
                media.maxPosition(listingId) + 1, now));
        return new UploadPermit(row.getId(), storage.uploadUrl(row.getObjectKey(), UPLOAD_PERMIT), "PUT",
                (int) UPLOAD_PERMIT.toSeconds());
    }

    /** Step 3: look at what really arrived in storage. Good: READY. Bad: the file and the row are deleted. */
    public MediaView confirm(UUID listingId, UUID mediaId, UUID userId) {
        listings.requireEditable(listingId, userId);
        ListingMedia row = find(listingId, mediaId);
        if (row.getStatus() == MediaStatus.READY) {
            return view(row);
        }
        StoredObject stored = storage.stat(row.getObjectKey()).orElseThrow(() ->
                new ApiException(HttpStatus.CONFLICT, "UPLOAD_NOT_FOUND", "The file has not been uploaded"));
        String contentType = normalize(stored.contentType());
        try {
            policies.get(row.getType()).validate(contentType, stored.sizeBytes());
        } catch (ApiException e) {
            storage.delete(row.getObjectKey());
            media.delete(row);
            throw e;
        }
        row.markReady(stored.sizeBytes(), contentType);
        return view(media.save(row));
    }

    public void delete(UUID listingId, UUID mediaId, UUID userId) {
        listings.requireEditable(listingId, userId);
        ListingMedia row = find(listingId, mediaId);
        storage.delete(row.getObjectKey());
        media.delete(row);
    }

    /** All finished files of one listing, for the details page. */
    public List<MediaView> mediaOf(UUID listingId) {
        return media.findByListingIdAndStatusOrderByPositionAsc(listingId, MediaStatus.READY).stream()
                .map(this::view)
                .toList();
    }

    /** The thumbnail of each listing (its first photo), in one query. Listings without a photo are left out. */
    public Map<UUID, String> thumbnailUrls(Collection<UUID> listingIds) {
        Map<UUID, String> urls = new HashMap<>();
        if (listingIds.isEmpty()) {
            return urls;
        }
        for (ListingMedia row : media.findByListingIdInAndStatusOrderByPositionAsc(listingIds, MediaStatus.READY)) {
            if (row.getType() == MediaType.IMAGE) {
                urls.computeIfAbsent(row.getListingId(), id -> storage.downloadUrl(row.getObjectKey(), VIEW_URL));
            }
        }
        return urls;
    }

    /** Throws away uploads that were allowed but never finished. Returns how many were removed. */
    public int purgePending(Instant olderThan) {
        List<ListingMedia> stale = media.findByStatusAndCreatedAtBefore(MediaStatus.PENDING, olderThan);
        for (ListingMedia row : stale) {
            storage.delete(row.getObjectKey());
            media.delete(row);
        }
        return stale.size();
    }

    private ListingMedia find(UUID listingId, UUID mediaId) {
        return media.findByIdAndListingId(mediaId, listingId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "MEDIA_NOT_FOUND", "File not found"));
    }

    private MediaView view(ListingMedia row) {
        return new MediaView(row.getId(), row.getType(), storage.downloadUrl(row.getObjectKey(), VIEW_URL),
                row.getPosition());
    }

    /** "Image/PNG; charset=x" becomes "image/png". */
    private static String normalize(String contentType) {
        String type = contentType == null ? "" : contentType;
        int semicolon = type.indexOf(';');
        return (semicolon >= 0 ? type.substring(0, semicolon) : type).trim().toLowerCase(Locale.ROOT);
    }
}
