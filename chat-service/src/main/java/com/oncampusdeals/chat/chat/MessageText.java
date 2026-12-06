package com.oncampusdeals.chat.chat;

import org.springframework.http.HttpStatus;

import com.oncampusdeals.chat.common.ApiException;

/**
 * The text of a message: trimmed, 1 to 2000 characters. It can only be created through
 * {@link #of}, so anything that holds a MessageText knows it is valid.
 */
public final class MessageText {

    public static final int MAX_LENGTH = 2000;

    private final String value;

    private MessageText(String value) {
        this.value = value;
    }

    public static MessageText of(String raw) {
        String text = raw == null ? "" : raw.strip();
        if (text.isEmpty() || text.length() > MAX_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MESSAGE",
                    "A message must be 1 to " + MAX_LENGTH + " characters");
        }
        return new MessageText(text);
    }

    public String value() {
        return value;
    }
}
