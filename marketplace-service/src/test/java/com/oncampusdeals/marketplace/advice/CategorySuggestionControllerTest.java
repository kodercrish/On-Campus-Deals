package com.oncampusdeals.marketplace.advice;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.oncampusdeals.marketplace.listing.Category;

@WebMvcTest(CategorySuggestionController.class)
class CategorySuggestionControllerTest {

    private static final String BODY = "{\"title\":\"Hero Sprint cycle\",\"description\":\"Used for a year\"}";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ListingAdvisor advisor;

    @Test
    void theGuessComesBackWithItsConfidence() throws Exception {
        when(advisor.guessCategory("Hero Sprint cycle", "Used for a year"))
                .thenReturn(Optional.of(new CategoryGuess(Category.CYCLES, 0.91, "c1")));

        mvc.perform(post("/api/listings/category-suggestion").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.category").value("CYCLES"))
                .andExpect(jsonPath("$.confidence").value(0.91));
    }

    @Test
    void withNoAdviceTheAnswerIsStillOkAndSaysSo() throws Exception {
        when(advisor.guessCategory(any(), any())).thenReturn(Optional.empty());

        mvc.perform(post("/api/listings/category-suggestion").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.category").doesNotExist());
    }

    @Test
    void aMissingTitleIsRefused() throws Exception {
        mvc.perform(post("/api/listings/category-suggestion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"no title\"}"))
                .andExpect(status().isBadRequest());
    }
}
