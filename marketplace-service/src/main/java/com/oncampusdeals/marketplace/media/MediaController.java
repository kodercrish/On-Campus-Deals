package com.oncampusdeals.marketplace.media;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.oncampusdeals.marketplace.common.CurrentUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/listings/{listingId}/media")
public class MediaController {

    private final MediaService service;

    public MediaController(MediaService service) {
        this.service = service;
    }

    /** Ask permission to upload one file. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UploadPermit requestUpload(@CurrentUser UUID userId, @PathVariable UUID listingId,
            @Valid @RequestBody MediaRequest request) {
        return service.requestUpload(listingId, userId, request);
    }

    /** Tell us the file was sent; we check it and mark it ready. */
    @PostMapping("/{mediaId}/confirm")
    public MediaView confirm(@CurrentUser UUID userId, @PathVariable UUID listingId, @PathVariable UUID mediaId) {
        return service.confirm(listingId, mediaId, userId);
    }

    @DeleteMapping("/{mediaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUser UUID userId, @PathVariable UUID listingId, @PathVariable UUID mediaId) {
        service.delete(listingId, mediaId, userId);
    }
}
