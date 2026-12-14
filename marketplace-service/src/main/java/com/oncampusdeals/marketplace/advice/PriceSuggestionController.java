package com.oncampusdeals.marketplace.advice;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/** "Suggest a price" on the sell form. */
@RestController
@RequestMapping("/api/listings/price-suggestion")
public class PriceSuggestionController {

    private final ListingAdvisor advisor;

    public PriceSuggestionController(ListingAdvisor advisor) {
        this.advisor = advisor;
    }

    @PostMapping
    public PriceSuggestionResponse suggest(@Valid @RequestBody PriceSuggestionRequest request) {
        String description = request.description() == null ? "" : request.description();
        return advisor.suggestPrice(request.title(), description, request.category(), request.condition())
                .map(PriceSuggestionResponse::of)
                .orElseGet(PriceSuggestionResponse::none);
    }
}
