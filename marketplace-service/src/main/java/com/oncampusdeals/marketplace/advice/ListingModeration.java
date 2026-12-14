package com.oncampusdeals.marketplace.advice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.oncampusdeals.marketplace.common.ApiException;

/**
 * Turns away listings the moderation model is sure about. Everything else is accepted, and so is
 * everything when the ML service is unavailable: there is no review queue in v1, and a down
 * model must not stop students from selling.
 */
@Component
public class ListingModeration {

    private static final Logger log = LoggerFactory.getLogger(ListingModeration.class);

    private final ListingAdvisor advisor;

    public ListingModeration(ListingAdvisor advisor) {
        this.advisor = advisor;
    }

    public void requireAllowed(String title, String description) {
        advisor.moderate(title, description).filter(ModerationVerdict::flagged).ifPresent(verdict -> {
            log.info("Listing rejected by moderation (model {}, score {})", verdict.modelVersion(), verdict.score());
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "LISTING_REJECTED",
                    "This listing looks like it breaks the rules (scams, deals outside the app, or banned items). "
                            + "Please change it and try again.");
        });
    }
}
