package com.oncampusdeals.marketplace.media;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.oncampusdeals.marketplace.common.ApiException;

@WebMvcTest(MediaController.class)
class MediaControllerTest {

    // spelled out because this package has its own MediaType
    private static final org.springframework.http.MediaType JSON = org.springframework.http.MediaType.APPLICATION_JSON;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private MediaService service;

    private final UUID user = UUID.randomUUID();
    private final UUID listing = UUID.randomUUID();

    @Test
    void permitIsAnswered201WithTheUploadUrl() throws Exception {
        UUID mediaId = UUID.randomUUID();
        when(service.requestUpload(eq(listing), eq(user), any(MediaRequest.class)))
                .thenReturn(new UploadPermit(mediaId, "https://storage/put-here", "PUT", 600));

        mvc.perform(post("/api/listings/{id}/media", listing).header("X-User-Id", user.toString())
                        .contentType(JSON)
                        .content("{\"type\":\"IMAGE\",\"contentType\":\"image/png\",\"sizeBytes\":1234}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mediaId").value(mediaId.toString()))
                .andExpect(jsonPath("$.uploadUrl").value("https://storage/put-here"))
                .andExpect(jsonPath("$.method").value("PUT"))
                .andExpect(jsonPath("$.expiresInSeconds").value(600));
    }

    @Test
    void aRequestWithoutASizeOrTypeIsRefused() throws Exception {
        mvc.perform(post("/api/listings/{id}/media", listing).header("X-User-Id", user.toString())
                        .contentType(JSON)
                        .content("{\"contentType\":\"image/png\",\"sizeBytes\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void ruleViolationsFromTheServiceKeepTheirStatus() throws Exception {
        when(service.requestUpload(eq(listing), eq(user), any(MediaRequest.class))).thenThrow(
                new ApiException(HttpStatus.CONFLICT, "MEDIA_LIMIT_REACHED", "A listing can have at most 5 image(s)"));

        mvc.perform(post("/api/listings/{id}/media", listing).header("X-User-Id", user.toString())
                        .contentType(JSON)
                        .content("{\"type\":\"IMAGE\",\"contentType\":\"image/png\",\"sizeBytes\":10}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEDIA_LIMIT_REACHED"));
    }

    @Test
    void confirmReturnsTheFinishedFile() throws Exception {
        UUID mediaId = UUID.randomUUID();
        when(service.confirm(listing, mediaId, user))
                .thenReturn(new MediaView(mediaId, MediaType.IMAGE, "https://storage/view", 0));

        mvc.perform(post("/api/listings/{id}/media/{mediaId}/confirm", listing, mediaId)
                        .header("X-User-Id", user.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://storage/view"))
                .andExpect(jsonPath("$.type").value("IMAGE"));
    }

    @Test
    void deleteAnswers204() throws Exception {
        UUID mediaId = UUID.randomUUID();

        mvc.perform(delete("/api/listings/{id}/media/{mediaId}", listing, mediaId)
                        .header("X-User-Id", user.toString()))
                .andExpect(status().isNoContent());

        verify(service).delete(listing, mediaId, user);
    }

    @Test
    void everyMediaEndpointNeedsASignedInUser() throws Exception {
        mvc.perform(post("/api/listings/{id}/media", listing).contentType(JSON)
                        .content("{\"type\":\"IMAGE\",\"contentType\":\"image/png\",\"sizeBytes\":10}"))
                .andExpect(status().isUnauthorized());
    }
}
