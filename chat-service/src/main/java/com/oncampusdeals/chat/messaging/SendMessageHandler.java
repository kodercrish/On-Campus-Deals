package com.oncampusdeals.chat.messaging;

import java.util.UUID;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.oncampusdeals.chat.chat.ChatService;
import com.oncampusdeals.chat.common.ApiException;

/**
 * SEND: save the message through the same ChatService.sendMessage that the REST endpoint uses.
 * The new message comes back to the sender (and the other person) as a MESSAGE frame through
 * the broker, so there is nothing to reply on success.
 */
@Component
public class SendMessageHandler implements FrameHandler {

    private static final Logger log = LoggerFactory.getLogger(SendMessageHandler.class);

    private final ChatService chatService;

    public SendMessageHandler(ChatService chatService) {
        this.chatService = chatService;
    }

    @Override
    public String type() {
        return "SEND";
    }

    @Override
    public void handle(UUID userId, ClientFrame frame, Consumer<ServerFrame> reply) {
        if (frame.chatId() == null) {
            reply.accept(ServerFrame.ErrorFrame.of("INVALID_FRAME", "chatId is missing", frame.clientMessageId()));
            return;
        }
        try {
            chatService.sendMessage(frame.chatId(), userId, frame.text(), frame.clientMessageId());
        } catch (ApiException e) {
            reply.accept(ServerFrame.ErrorFrame.of(e.getCode(), e.getMessage(), frame.clientMessageId()));
        } catch (RuntimeException e) {
            log.error("Could not handle a SEND frame", e);
            reply.accept(ServerFrame.ErrorFrame.of("INTERNAL_ERROR", "Something went wrong", frame.clientMessageId()));
        }
    }
}
