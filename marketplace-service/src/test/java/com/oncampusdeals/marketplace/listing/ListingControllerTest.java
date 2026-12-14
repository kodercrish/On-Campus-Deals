package com.oncampusdeals.marketplace.listing;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.oncampusdeals.marketplace.advice.ListingModeration;
import com.oncampusdeals.marketplace.common.ApiException;

@WebMvcTest(ListingController.class)
class ListingControllerTest {

    private static final String VALID = """
            {"title":"Hero cycle","description":"Barely used","price":3500.00,"category":"CYCLES","condition":"LIKE_NEW"}""";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ListingService service;
    @MockitoBean
    private ListingModeration moderation;

    private final UUID user = UUID.randomUUID();

    private Listing listing() {
        return Listing.create(user, "Hero cycle", "Barely used", new BigDecimal("3500.00"), Category.CYCLES,
                Condition.LIKE_NEW, Instant.parse("2026-01-01T10:00:00Z"));
    }

    @Test
    void createAnswers201WithTheNewListing() throws Exception {
        Listing created = listing();
        when(service.create(eq(user), any(ListingRequest.class))).thenReturn(created);

        mvc.perform(post("/api/listings").header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(created.getId().toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.price").value(3500.00))
                .andExpect(jsonPath("$.ownerId").value(user.toString()));
    }

    @Test
    void theUserIsTakenFromTheHeaderNeverFromTheBody() throws Exception {
        when(service.create(eq(user), any(ListingRequest.class))).thenReturn(listing());

        mvc.perform(post("/api/listings").header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID.replace("{", "{\"ownerId\":\"" + UUID.randomUUID() + "\",")))
                .andExpect(status().isCreated());

        verify(service).create(eq(user), any(ListingRequest.class));
    }

    @Test
    void invalidFieldsAreListedInTheError() throws Exception {
        String invalid = """
                {"title":"  ","description":"d","price":-5,"condition":"NEW"}""";

        mvc.perform(post("/api/listings").header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("title"),
                        org.hamcrest.Matchers.containsString("price"),
                        org.hamcrest.Matchers.containsString("category"))));
    }

    @Test
    void aTooLongTitleIsRefused() throws Exception {
        String longTitle = "x".repeat(121);

        mvc.perform(post("/api/listings").header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID.replace("Hero cycle", longTitle)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void anUnknownCategoryIsABadRequest() throws Exception {
        mvc.perform(post("/api/listings").header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID.replace("CYCLES", "SPACESHIPS")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void withoutTheUserHeaderTheAnswerIs401() throws Exception {
        mvc.perform(post("/api/listings").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void editGoesThroughTheService() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.edit(eq(id), eq(user), any(ListingRequest.class))).thenReturn(listing());

        mvc.perform(put("/api/listings/{id}", id).header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Hero cycle"));
    }

    @Test
    void notBeingTheOwnerIs403() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.markSold(id, user)).thenThrow(
                new ApiException(HttpStatus.FORBIDDEN, "NOT_OWNER", "Only the owner can do this"));

        mvc.perform(post("/api/listings/{id}/sold", id).header("X-User-Id", user.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_OWNER"))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void anInvalidStatusChangeIs409() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.relist(id, user)).thenThrow(
                new ApiException(HttpStatus.CONFLICT, "INVALID_STATUS_CHANGE", "An ACTIVE listing cannot become ACTIVE"));

        mvc.perform(post("/api/listings/{id}/relist", id).header("X-User-Id", user.toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_CHANGE"));
    }

    @Test
    void soldAndRelistReturnTheListing() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.markSold(id, user)).thenReturn(listing());
        when(service.relist(id, user)).thenReturn(listing());

        mvc.perform(post("/api/listings/{id}/sold", id).header("X-User-Id", user.toString()))
                .andExpect(status().isOk());
        mvc.perform(post("/api/listings/{id}/relist", id).header("X-User-Id", user.toString()))
                .andExpect(status().isOk());
    }

    @Test
    void removeAnswers204() throws Exception {
        UUID id = UUID.randomUUID();

        mvc.perform(delete("/api/listings/{id}", id).header("X-User-Id", user.toString()))
                .andExpect(status().isNoContent());

        verify(service).remove(id, user);
    }

    @Test
    void anIdThatIsNotAUuidIsABadRequest() throws Exception {
        mvc.perform(delete("/api/listings/not-a-uuid").header("X-User-Id", user.toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aListingTheModerationModelRejectsIsNotSavedAndTheSellerIsToldWhy() throws Exception {
        org.mockito.Mockito.doThrow(new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "LISTING_REJECTED", "Please change it"))
                .when(moderation).requireAllowed("Hero cycle", "Barely used");

        mvc.perform(post("/api/listings").header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("LISTING_REJECTED"));

        org.mockito.Mockito.verifyNoInteractions(service);
    }

    @Test
    void anEditIsCheckedByModerationToo() throws Exception {
        UUID id = UUID.randomUUID();
        org.mockito.Mockito.doThrow(new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "LISTING_REJECTED", "Please change it"))
                .when(moderation).requireAllowed("Hero cycle", "Barely used");

        mvc.perform(put("/api/listings/{id}", id).header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isUnprocessableEntity());

        org.mockito.Mockito.verifyNoInteractions(service);
    }
}
