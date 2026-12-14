package com.oncampusdeals.marketplace.advice;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/** "Looks like Books" on the sell form. */
@RestController
@RequestMapping("/api/listings/category-suggestion")
public class CategorySuggestionController {

    private final ListingAdvisor advisor;

    public CategorySuggestionController(ListingAdvisor advisor) {
        this.advisor = advisor;
    }

    @PostMapping
    public CategorySuggestionResponse suggest(@Valid @RequestBody CategorySuggestionRequest request) {
        String description = request.description() == null ? "" : request.description();
        return advisor.guessCategory(request.title(), description)
                .map(CategorySuggestionResponse::of)
                .orElseGet(CategorySuggestionResponse::none);
    }
}
