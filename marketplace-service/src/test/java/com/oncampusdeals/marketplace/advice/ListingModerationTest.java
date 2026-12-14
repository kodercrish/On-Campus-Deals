package com.oncampusdeals.marketplace.advice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.oncampusdeals.marketplace.common.ApiException;

class ListingModerationTest {

    private final ListingAdvisor advisor = mock(ListingAdvisor.class);
    private final ListingModeration moderation = new ListingModeration(advisor);

    @Test
    void aFlaggedListingIsTurnedAwayWithAnExplanation() {
        when(advisor.moderate("Cheap laptop", "Pay advance")).thenReturn(Optional.of(new ModerationVerdict(true, 0.99, "m1")));

        assertThatThrownBy(() -> moderation.requireAllowed("Cheap laptop", "Pay advance"))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(e.getCode()).isEqualTo("LISTING_REJECTED");
                    assertThat(e.getMessage()).contains("change it");
                });
    }

    @Test
    void aListingThatPassesIsAccepted() {
        when(advisor.moderate("Desk lamp", "Works")).thenReturn(Optional.of(new ModerationVerdict(false, 0.02, "m1")));

        assertThatCode(() -> moderation.requireAllowed("Desk lamp", "Works")).doesNotThrowAnyException();
    }

    @Test
    void withNoAdviceTheListingIsAcceptedBecauseADownModelMustNotStopSelling() {
        when(advisor.moderate("Anything", "")).thenReturn(Optional.empty());

        assertThatCode(() -> moderation.requireAllowed("Anything", "")).doesNotThrowAnyException();
    }
}
