package com.oncampusdeals.chat.chat;

import java.time.Instant;
import java.util.UUID;

/**
 * A chat as shown in "My chats" and in the chat header.
 *
 * @param canSend     false when the listing is sold or removed: the chat is then read-only
 * @param unreadCount messages from the other person that this user has not seen yet
 */
public record ChatView(
        UUID id,
        ListingView listing,
        UserView otherUser,
        String lastMessagePreview,
        Instant lastMessageAt,
        boolean canSend,
        long unreadCount) {

    public record ListingView(UUID id, String title, String thumbnailUrl, ListingStatus status) {
    }

    public record UserView(UUID userId, String name) {
    }
}
