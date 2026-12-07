package com.oncampusdeals.chat.messaging;

import java.util.UUID;

/**
 * What the browser sends over the socket: {"type":"SEND","chatId":"...","clientMessageId":"c-17","text":"Hi"}.
 * Only SEND exists in v1; "typing" or "read" would be new types with their own handlers.
 */
public record ClientFrame(String type, UUID chatId, String clientMessageId, String text) {
}
