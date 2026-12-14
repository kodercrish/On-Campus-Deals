package com.oncampusdeals.marketplace.listing;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.oncampusdeals.marketplace.advice.ListingModeration;
import com.oncampusdeals.marketplace.common.CurrentUser;

import jakarta.validation.Valid;

/** Create, edit and change the status of listings. The user always comes from X-User-Id. */
@RestController
@RequestMapping("/api/listings")
public class ListingController {

    private final ListingService service;
    private final ListingModeration moderation;

    public ListingController(ListingService service, ListingModeration moderation) {
        this.service = service;
        this.moderation = moderation;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ListingResponse create(@CurrentUser UUID userId, @Valid @RequestBody ListingRequest request) {
        // Checked here, before the transaction starts, so no database connection waits on the ML service.
        moderation.requireAllowed(request.title(), request.description());
        return ListingResponse.from(service.create(userId, request));
    }

    @PutMapping("/{id}")
    public ListingResponse edit(@CurrentUser UUID userId, @PathVariable UUID id,
            @Valid @RequestBody ListingRequest request) {
        moderation.requireAllowed(request.title(), request.description());
        return ListingResponse.from(service.edit(id, userId, request));
    }

    @PostMapping("/{id}/sold")
    public ListingResponse markSold(@CurrentUser UUID userId, @PathVariable UUID id) {
        return ListingResponse.from(service.markSold(id, userId));
    }

    @PostMapping("/{id}/relist")
    public ListingResponse relist(@CurrentUser UUID userId, @PathVariable UUID id) {
        return ListingResponse.from(service.relist(id, userId));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@CurrentUser UUID userId, @PathVariable UUID id) {
        service.remove(id, userId);
    }
}
