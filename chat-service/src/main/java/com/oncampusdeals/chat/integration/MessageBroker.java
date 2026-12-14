package com.oncampusdeals.chat.integration;

import java.util.function.Consumer;

/**
 * Carries a saved message to every replica. Redis pub/sub today; Kafka or RabbitMQ later
 * would be one more implementation, with no change to ChatService.
 */
public interface MessageBroker {

    void publish(ChatEvent event);

    /** Register what should happen when an event arrives (from any replica, including this one). */
    void onEvent(Consumer<ChatEvent> listener);
}
