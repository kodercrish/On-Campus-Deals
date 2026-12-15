package com.oncampusdeals.chat.chat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.oncampusdeals.chat.common.CurrentUser;

import jakarta.validation.Valid;

/** The REST side of chat. Live messages use the WebSocket (see the messaging package). */
@RestController
@RequestMapping("/api/chats")
public class ChatController {

    private final ChatService service;

    public ChatController(ChatService service) {
        this.service = service;
    }

    /** Start a chat with a listing's owner, or get the one that already exists. */
    @PostMapping
    public ChatView open(@CurrentUser UUID userId, @Valid @RequestBody OpenChatRequest request) {
        return service.openChat(userId, request.listingId());
    }

    @GetMapping
    public PageResponse<ChatView> myChats(@CurrentUser UUID userId, @RequestParam(defaultValue = "0") int page) {
        return service.myChats(userId, page);
    }

    /** The number of unread messages across all chats, for the badge in the header. */
    @GetMapping("/unread")
    public Map<String, Long> unread(@CurrentUser UUID userId) {
        return Map.of("count", service.unreadCount(userId));
    }

    /** The user has the chat open: everything in it counts as read. */
    @PostMapping("/{chatId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@CurrentUser UUID userId, @PathVariable UUID chatId) {
        service.markRead(chatId, userId);
    }

    @GetMapping("/{chatId}")
    public ChatView get(@CurrentUser UUID userId, @PathVariable UUID chatId) {
        return service.getChat(chatId, userId);
    }

    /** Newest first. Pass "before" (the time of the oldest message you have) for older ones. */
    @GetMapping("/{chatId}/messages")
    public List<MessageView> history(@CurrentUser UUID userId, @PathVariable UUID chatId,
            @RequestParam(required = false) Instant before, @RequestParam(defaultValue = "0") int limit) {
        return service.history(chatId, userId, before, limit);
    }

    /** Send without a WebSocket (a fallback, and handy for tests). */
    @PostMapping("/{chatId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageView send(@CurrentUser UUID userId, @PathVariable UUID chatId,
            @RequestBody SendMessageRequest request) {
        return service.sendMessage(chatId, userId, request.text(), null);
    }
}
