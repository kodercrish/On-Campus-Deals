package com.oncampusdeals.marketplace.browse;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.oncampusdeals.marketplace.common.ApiException;

/** Service-to-service lookups for chat-service. Not routed by the gateway. */
@RestController
public class InternalListingController {

    private static final int MAX_IDS = 100;

    private final BrowseService service;

    public InternalListingController(BrowseService service) {
        this.service = service;
    }

    /** Facts about many listings in one call, e.g. one page of "My chats". */
    @GetMapping("/internal/listings")
    public List<ListingSummary> listings(@RequestParam List<UUID> ids) {
        if (ids.size() > MAX_IDS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TOO_MANY_IDS", "At most " + MAX_IDS + " ids per call");
        }
        return service.summaries(ids);
    }
}
