package com.oncampusdeals.chat.chat;

/** The text is checked by {@link MessageText}, which gives the same error over REST and WebSocket. */
public record SendMessageRequest(String text) {
}
