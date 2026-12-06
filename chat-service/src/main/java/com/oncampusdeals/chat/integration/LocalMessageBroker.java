package com.oncampusdeals.chat.integration;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Delivers inside this one process. For a single replica, local runs and tests: no Redis needed. */
@Component
@ConditionalOnProperty(name = "chat.broker", havingValue = "local")
public class LocalMessageBroker implements MessageBroker {

    private final List<Consumer<ChatEvent>> listeners = new CopyOnWriteArrayList<>();

    @Override
    public void publish(ChatEvent event) {
        listeners.forEach(listener -> listener.accept(event));
    }

    @Override
    public void onEvent(Consumer<ChatEvent> listener) {
        listeners.add(listener);
    }
}
