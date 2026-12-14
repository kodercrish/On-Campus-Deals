package com.oncampusdeals.chat.messaging;

import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.oncampusdeals.chat.integration.ChatEvent;
import com.oncampusdeals.chat.integration.MessageBroker;

/**
 * Receives every saved message (from this replica or another) and pushes it to the buyer's and
 * the seller's sockets that are open here. People connected to other replicas get it there.
 */
@Component
public class ChatEventDeliverer {

    private final SessionRegistry registry;
    private final FrameSender sender;

    public ChatEventDeliverer(MessageBroker broker, SessionRegistry registry, FrameSender sender) {
        this.registry = registry;
        this.sender = sender;
        broker.onEvent(this::deliver);
    }

    void deliver(ChatEvent event) {
        for (UUID user : Set.of(event.buyerId(), event.sellerId())) {
            // Only the sender gets the client's own id back: two people can pick the same id.
            String clientMessageId = user.equals(event.message().senderId()) ? event.clientMessageId() : null;
            ServerFrame frame = ServerFrame.MessageFrame.of(event.chatId(), event.message(), clientMessageId);
            registry.sessionsOf(user).forEach(session -> sender.send(session, frame));
        }
    }
}
