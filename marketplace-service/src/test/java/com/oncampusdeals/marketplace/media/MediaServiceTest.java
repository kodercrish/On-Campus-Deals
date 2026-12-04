package com.oncampusdeals.marketplace.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.oncampusdeals.marketplace.common.ApiException;
import com.oncampusdeals.marketplace.listing.ListingService;

class MediaServiceTest {

    private static final long MB = 1024 * 1024;

    private final Instant now = Instant.parse("2026-01-01T10:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final UUID owner = UUID.randomUUID();
    private final UUID listingId = UUID.randomUUID();

    private final MediaRepository repository = mock(MediaRepository.class);
    private final ListingService listings = mock(ListingService.class);
    private final FakeMediaStorage storage = new FakeMediaStorage();
    private final MediaService service = new MediaService(repository,
            new MediaPolicyRegistry(List.of(new ImagePolicy(), new VideoPolicy())), storage, listings, clock);

    // ---- step 1: the permit ----

    @Test
    void permitIsIssuedAndAPendingRowIsSaved() {
        when(repository.countUsedSlots(eq(listingId), eq(MediaType.IMAGE), eq(MediaStatus.READY), any())).thenReturn(0L);
        when(repository.maxPosition(listingId)).thenReturn(-1);
        when(repository.save(any(ListingMedia.class))).thenAnswer(call -> call.getArgument(0));

        UploadPermit permit = service.requestUpload(listingId, owner,
                new MediaRequest(MediaType.IMAGE, "Image/PNG", 2 * MB));

        verify(listings).requireEditable(listingId, owner);
        assertThat(permit.method()).isEqualTo("PUT");
        assertThat(permit.expiresInSeconds()).isEqualTo(600);
        assertThat(permit.uploadUrl()).startsWith("https://storage.test/upload/listings/" + listingId + "/");
        assertThat(permit.uploadUrl()).endsWith(permit.mediaId().toString());
    }

    @Test
    void newFilesGoAfterTheOnesAlreadyThere() {
        when(repository.maxPosition(listingId)).thenReturn(2);
        when(repository.save(any(ListingMedia.class))).thenAnswer(call -> call.getArgument(0));

        service.requestUpload(listingId, owner, new MediaRequest(MediaType.IMAGE, "image/png", MB));

        verify(repository).save(org.mockito.ArgumentMatchers.argThat(row -> row.getPosition() == 3
                && row.getStatus() == MediaStatus.PENDING && row.getContentType().equals("image/png")));
    }

    @Test
    void fileThatBreaksTheRulesGetsNoPermit() {
        assertThatThrownBy(() -> service.requestUpload(listingId, owner,
                new MediaRequest(MediaType.IMAGE, "image/gif", MB)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("INVALID_MEDIA"));

        verify(repository, never()).save(any());
    }

    @Test
    void sixthImageIsRefused() {
        when(repository.countUsedSlots(eq(listingId), eq(MediaType.IMAGE), eq(MediaStatus.READY), any())).thenReturn(5L);

        assertThatThrownBy(() -> service.requestUpload(listingId, owner,
                new MediaRequest(MediaType.IMAGE, "image/png", MB)))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getCode()).isEqualTo("MEDIA_LIMIT_REACHED");
                });
        verify(repository, never()).save(any());
    }

    @Test
    void secondVideoIsRefused() {
        when(repository.countUsedSlots(eq(listingId), eq(MediaType.VIDEO), eq(MediaStatus.READY), any())).thenReturn(1L);

        assertThatThrownBy(() -> service.requestUpload(listingId, owner,
                new MediaRequest(MediaType.VIDEO, "video/mp4", MB)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("MEDIA_LIMIT_REACHED"));
    }

    @Test
    void someoneElsesListingGetsNoPermit() {
        when(listings.requireEditable(listingId, owner)).thenThrow(
                new ApiException(HttpStatus.FORBIDDEN, "NOT_OWNER", "Only the owner can do this"));

        assertThatThrownBy(() -> service.requestUpload(listingId, owner,
                new MediaRequest(MediaType.IMAGE, "image/png", MB)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("NOT_OWNER"));
        verify(repository, never()).save(any());
    }

    // ---- step 3: the confirm ----

    @Test
    void confirmMarksTheFileReadyWithWhatStorageReports() {
        ListingMedia row = pendingImage();
        storage.put(row.getObjectKey(), 3 * MB, "image/png");
        when(repository.findByIdAndListingId(row.getId(), listingId)).thenReturn(Optional.of(row));
        when(repository.save(row)).thenReturn(row);

        MediaView view = service.confirm(listingId, row.getId(), owner);

        assertThat(row.getStatus()).isEqualTo(MediaStatus.READY);
        assertThat(row.getSizeBytes()).isEqualTo(3 * MB);
        assertThat(view.url()).isEqualTo("https://storage.test/view/" + row.getObjectKey());
        assertThat(view.type()).isEqualTo(MediaType.IMAGE);
    }

    @Test
    void confirmingTwiceIsHarmless() {
        ListingMedia row = pendingImage();
        row.markReady(MB, "image/png");
        when(repository.findByIdAndListingId(row.getId(), listingId)).thenReturn(Optional.of(row));

        MediaView view = service.confirm(listingId, row.getId(), owner);

        assertThat(view.id()).isEqualTo(row.getId());
        verify(repository, never()).save(any());
    }

    @Test
    void confirmWithoutAnUploadedFileIsAConflict() {
        ListingMedia row = pendingImage();
        when(repository.findByIdAndListingId(row.getId(), listingId)).thenReturn(Optional.of(row));

        assertThatThrownBy(() -> service.confirm(listingId, row.getId(), owner))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("UPLOAD_NOT_FOUND"));
        assertThat(row.getStatus()).isEqualTo(MediaStatus.PENDING);
    }

    @Test
    void anOversizedFileThatWasUploadedAnywayIsThrownAway() {
        ListingMedia row = pendingImage();
        storage.put(row.getObjectKey(), 9 * MB, "image/png");   // permit said small, the file is 9 MB
        when(repository.findByIdAndListingId(row.getId(), listingId)).thenReturn(Optional.of(row));

        assertThatThrownBy(() -> service.confirm(listingId, row.getId(), owner))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("INVALID_MEDIA"));

        assertThat(storage.has(row.getObjectKey())).isFalse();
        verify(repository).delete(row);
    }

    @Test
    void aFileOfTheWrongTypeThatWasUploadedAnywayIsThrownAway() {
        ListingMedia row = pendingImage();
        storage.put(row.getObjectKey(), MB, "application/x-msdownload");
        when(repository.findByIdAndListingId(row.getId(), listingId)).thenReturn(Optional.of(row));

        assertThatThrownBy(() -> service.confirm(listingId, row.getId(), owner)).isInstanceOf(ApiException.class);

        assertThat(storage.has(row.getObjectKey())).isFalse();
        verify(repository).delete(row);
    }

    @Test
    void confirmingAnUnknownFileIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(repository.findByIdAndListingId(unknown, listingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirm(listingId, unknown, owner))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    // ---- delete, view, clean-up ----

    @Test
    void deleteRemovesTheFileAndTheRow() {
        ListingMedia row = pendingImage();
        storage.put(row.getObjectKey(), MB, "image/png");
        when(repository.findByIdAndListingId(row.getId(), listingId)).thenReturn(Optional.of(row));

        service.delete(listingId, row.getId(), owner);

        verify(listings).requireEditable(listingId, owner);
        assertThat(storage.has(row.getObjectKey())).isFalse();
        verify(repository).delete(row);
    }

    @Test
    void thumbnailIsTheFirstPhotoAndAVideoNeverCounts() {
        UUID withPhotos = UUID.randomUUID();
        UUID videoOnly = UUID.randomUUID();
        ListingMedia second = ready(withPhotos, MediaType.IMAGE, 1);
        ListingMedia first = ready(withPhotos, MediaType.IMAGE, 0);
        ListingMedia video = ready(videoOnly, MediaType.VIDEO, 0);
        when(repository.findByListingIdInAndStatusOrderByPositionAsc(List.of(withPhotos, videoOnly), MediaStatus.READY))
                .thenReturn(List.of(video, first, second));   // already ordered by position in the database

        Map<UUID, String> thumbnails = service.thumbnailUrls(List.of(withPhotos, videoOnly));

        assertThat(thumbnails).containsOnlyKeys(withPhotos);
        assertThat(thumbnails.get(withPhotos)).endsWith(first.getId().toString());
    }

    @Test
    void thumbnailsForNoListingsNeedNoQuery() {
        assertThat(service.thumbnailUrls(List.of())).isEmpty();

        verify(repository, never()).findByListingIdInAndStatusOrderByPositionAsc(any(), any());
    }

    @Test
    void abandonedUploadsArePurged() {
        ListingMedia stale = pendingImage();
        storage.put(stale.getObjectKey(), MB, "image/png");
        Instant cutoff = now.minusSeconds(3600);
        when(repository.findByStatusAndCreatedAtBefore(MediaStatus.PENDING, cutoff)).thenReturn(List.of(stale));

        int removed = service.purgePending(cutoff);

        assertThat(removed).isEqualTo(1);
        assertThat(storage.has(stale.getObjectKey())).isFalse();
        verify(repository).delete(stale);
    }

    // ---- helpers ----

    private ListingMedia pendingImage() {
        return ListingMedia.pending(listingId, MediaType.IMAGE, "image/png", 0, now);
    }

    private ListingMedia ready(UUID forListing, MediaType type, int position) {
        ListingMedia row = ListingMedia.pending(forListing, type, "image/png", position, now);
        row.markReady(MB, "image/png");
        return row;
    }
}
