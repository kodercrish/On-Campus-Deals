package com.oncampusdeals.chat.chat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.oncampusdeals.chat.common.ApiException;

@WebMvcTest(ChatController.class)
class ChatControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ChatService service;

    private final UUID user = UUID.randomUUID();
    private final UUID chatId = UUID.randomUUID();
    private final UUID listingId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-01-01T10:00:00Z");

    private ChatView view() {
        return new ChatView(chatId, new ChatView.ListingView(listingId, "Physics book", "https://img/1", ListingStatus.ACTIVE),
                new ChatView.UserView(UUID.randomUUID(), "Asha"), "hello", now, true, 2);
    }

    @Test
    void openingAChatReturnsIt() throws Exception {
        when(service.openChat(user, listingId)).thenReturn(view());

        mvc.perform(post("/api/chats").header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"listingId\":\"" + listingId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(chatId.toString()))
                .andExpect(jsonPath("$.listing.title").value("Physics book"))
                .andExpect(jsonPath("$.otherUser.name").value("Asha"))
                .andExpect(jsonPath("$.canSend").value(true));
    }

    @Test
    void openingWithoutAListingIdIsRefused() throws Exception {
        mvc.perform(post("/api/chats").header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void myChatsComeInPages() throws Exception {
        when(service.myChats(user, 2)).thenReturn(new PageResponse<>(List.of(view()), 2, 20, 41, 3));

        mvc.perform(get("/api/chats").param("page", "2").header("X-User-Id", user.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].lastMessagePreview").value("hello"))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void theChatHeaderTellsWhetherSendingIsAllowed() throws Exception {
        when(service.getChat(chatId, user)).thenReturn(view());

        mvc.perform(get("/api/chats/{id}", chatId).header("X-User-Id", user.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canSend").value(true));
    }

    @Test
    void historyPassesTheBeforeTimeAndLimitOn() throws Exception {
        Instant before = Instant.parse("2026-01-01T09:00:00Z");
        when(service.history(chatId, user, before, 10)).thenReturn(
                List.of(new MessageView(UUID.randomUUID(), user, "older", before.minusSeconds(5))));

        mvc.perform(get("/api/chats/{id}/messages", chatId).header("X-User-Id", user.toString())
                        .param("before", "2026-01-01T09:00:00Z").param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].text").value("older"))
                .andExpect(jsonPath("$[0].createdAt").value("2026-01-01T08:59:55Z"));
    }

    @Test
    void historyWithoutParametersAsksForTheNewestMessages() throws Exception {
        when(service.history(chatId, user, null, 0)).thenReturn(List.of());

        mvc.perform(get("/api/chats/{id}/messages", chatId).header("X-User-Id", user.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void sendingOverRestAnswers201() throws Exception {
        when(service.sendMessage(eq(chatId), eq(user), eq("hello"), eq(null)))
                .thenReturn(new MessageView(UUID.randomUUID(), user, "hello", now));

        mvc.perform(post("/api/chats/{id}/messages", chatId).header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hello\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("hello"))
                .andExpect(jsonPath("$.senderId").value(user.toString()));
    }

    @Test
    void ruleViolationsKeepTheirStatusAndCode() throws Exception {
        when(service.sendMessage(eq(chatId), eq(user), any(), any())).thenThrow(
                new ApiException(HttpStatus.CONFLICT, "CHAT_CLOSED", "This listing is no longer available"));

        mvc.perform(post("/api/chats/{id}/messages", chatId).header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hello\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CHAT_CLOSED"));
    }

    @Test
    void marketplaceBeingDownIs503() throws Exception {
        when(service.getChat(chatId, user)).thenThrow(
                new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "LISTINGS_UNAVAILABLE", "Listings are not available right now"));

        mvc.perform(get("/api/chats/{id}", chatId).header("X-User-Id", user.toString()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("LISTINGS_UNAVAILABLE"));
    }

    @Test
    void everyEndpointNeedsASignedInUser() throws Exception {
        mvc.perform(get("/api/chats")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/chats/{id}/messages", chatId).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sendingTheUserIdInTheBodyChangesNothing() throws Exception {
        when(service.sendMessage(eq(chatId), eq(user), any(), any()))
                .thenReturn(new MessageView(UUID.randomUUID(), user, "hi", now));

        mvc.perform(post("/api/chats/{id}/messages", chatId).header("X-User-Id", user.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"hi\",\"senderId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isCreated());

        verify(service).sendMessage(eq(chatId), eq(user), eq("hi"), eq(null));
    }

    @Test
    void theUnreadBadgeCountComesFromTheService() throws Exception {
        when(service.unreadCount(user)).thenReturn(4L);

        mvc.perform(get("/api/chats/unread").header("X-User-Id", user.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(4));
    }

    @Test
    void markingAChatReadAnswersNoContent() throws Exception {
        mvc.perform(post("/api/chats/{id}/read", chatId).header("X-User-Id", user.toString()))
                .andExpect(status().isNoContent());

        verify(service).markRead(chatId, user);
    }
}
