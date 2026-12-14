package com.oncampusdeals.chat.messaging;

import java.util.UUID;

import com.oncampusdeals.chat.chat.MessageView;

/** What the server sends over the socket. */
public sealed interface ServerFrame {

    /** A new message in one of the user's chats. */
    record MessageFrame(String type, UUID chatId, MessageView message, String clientMessageId) implements ServerFrame {
        public static MessageFrame of(UUID chatId, MessageView message, String clientMessageId) {
            return new MessageFrame("MESSAGE", chatId, message, clientMessageId);
        }
    }

    /** Something the user tried did not work, e.g. code CHAT_CLOSED. */
    record ErrorFrame(String type, String code, String message, String clientMessageId) implements ServerFrame {
        public static ErrorFrame of(String code, String message, String clientMessageId) {
            return new ErrorFrame("ERROR", code, message, clientMessageId);
        }
    }
}
