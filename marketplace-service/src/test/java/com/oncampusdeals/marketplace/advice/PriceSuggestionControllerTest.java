package com.oncampusdeals.marketplace.advice;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;

@WebMvcTest(PriceSuggestionController.class)
class PriceSuggestionControllerTest {

    private static final String BODY = """
            {"title":"Hero Sprint cycle","description":"Used for a year","category":"CYCLES","condition":"USED"}""";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ListingAdvisor advisor;

    private final String user = UUID.randomUUID().toString();

    @Test
    void aSuggestionComesBackWithItsRange() throws Exception {
        when(advisor.suggestPrice("Hero Sprint cycle", "Used for a year", Category.CYCLES, Condition.USED)).thenReturn(
                Optional.of(new PriceSuggestion(new BigDecimal("4140"), new BigDecimal("3380"), new BigDecimal("4890"), "v1")));

        mvc.perform(post("/api/listings/price-suggestion").header("X-User-Id", user)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.suggestedPrice").value(4140))
                .andExpect(jsonPath("$.low").value(3380))
                .andExpect(jsonPath("$.high").value(4890));
    }

    @Test
    void withNoAdviceTheAnswerIsStillOkAndSaysSo() throws Exception {
        when(advisor.suggestPrice(any(), any(), any(), any())).thenReturn(Optional.empty());

        mvc.perform(post("/api/listings/price-suggestion").header("X-User-Id", user)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.suggestedPrice").doesNotExist());
    }

    @Test
    void aMissingDescriptionIsAllowed() throws Exception {
        when(advisor.suggestPrice("Lamp", "", Category.ELECTRONICS, Condition.NEW)).thenReturn(Optional.empty());

        mvc.perform(post("/api/listings/price-suggestion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Lamp\",\"category\":\"ELECTRONICS\",\"condition\":\"NEW\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void anIncompleteRequestIsRefused() throws Exception {
        mvc.perform(post("/api/listings/price-suggestion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"category\":\"CYCLES\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}
