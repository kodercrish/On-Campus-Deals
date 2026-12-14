package com.oncampusdeals.chat.chat;

import java.time.Instant;
import java.util.UUID;

/** A message as the browser sees it. */
public record MessageView(UUID id, UUID senderId, String text, Instant createdAt) {

    public static MessageView from(Message message) {
        return new MessageView(message.getId(), message.getSenderId(), message.getBody(), message.getCreatedAt());
    }
}
