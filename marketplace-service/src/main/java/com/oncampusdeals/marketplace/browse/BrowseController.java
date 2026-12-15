package com.oncampusdeals.marketplace.browse;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.oncampusdeals.marketplace.common.CurrentUser;
import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;

/** Browse, search and look at listings. */
@RestController
@RequestMapping("/api/listings")
public class BrowseController {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;

    private final BrowseService service;

    public BrowseController(BrowseService service) {
        this.service = service;
    }

    /** Active listings of other students. Every parameter is optional. */
    @GetMapping
    public PageResponse<ListingCard> search(
            @CurrentUser UUID userId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) Condition condition,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) int size) {
        SearchCriteria criteria = new SearchCriteria(q, category, condition, minPrice, maxPrice,
                ListingSort.fromParam(sort), Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        return service.search(criteria, userId);
    }

    /** The signed-in user's own listings. */
    @GetMapping("/mine")
    public List<ListingCard> mine(@CurrentUser UUID userId) {
        return service.mine(userId);
    }

    /** Great deals right now: listings priced well below what the model thinks they are worth. */
    @GetMapping("/deals")
    public List<ListingCard> deals(@CurrentUser UUID userId, @RequestParam(defaultValue = "8") int limit) {
        return service.topDeals(userId, Math.min(Math.max(limit, 1), 24));
    }

    /** For a search: other listings about the same thing, closest first. */
    @GetMapping("/related")
    public List<ListingCard> related(@CurrentUser UUID userId, @RequestParam String q,
            @RequestParam(required = false) Category category, @RequestParam(defaultValue = "12") int limit) {
        return service.related(q, category, userId, Math.min(Math.max(limit, 1), 20));
    }

    @GetMapping("/{id}/insights")
    public ListingInsights insights(@PathVariable UUID id) {
        return service.insights(id);
    }

    @GetMapping("/{id}")
    public ListingDetails details(@PathVariable UUID id) {
        return service.details(id);
    }
}
