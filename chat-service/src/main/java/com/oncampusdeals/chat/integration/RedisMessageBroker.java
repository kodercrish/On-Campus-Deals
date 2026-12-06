package com.oncampusdeals.chat.integration;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Redis pub/sub on one channel. Redis stores nothing: if a replica misses an event, the browser
 * reloads the history from the database when it reconnects, so no message is lost.
 */
@Component
@ConditionalOnProperty(name = "chat.broker", havingValue = "redis", matchIfMissing = true)
public class RedisMessageBroker implements MessageBroker, MessageListener {

    public static final String CHANNEL = "chat-events";

    private static final Logger log = LoggerFactory.getLogger(RedisMessageBroker.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final List<Consumer<ChatEvent>> listeners = new CopyOnWriteArrayList<>();

    public RedisMessageBroker(StringRedisTemplate redis, ObjectMapper mapper) {
        this.redis = redis;
        this.mapper = mapper;
    }

    @Override
    public void publish(ChatEvent event) {
        try {
            redis.convertAndSend(CHANNEL, mapper.writeValueAsString(event));
        } catch (JsonProcessingException | RuntimeException e) {
            // The message is already saved. Without Redis, at least people on this replica still get it live.
            log.warn("Could not publish to Redis, delivering on this replica only: {}", e.getMessage());
            deliver(event);
        }
    }

    @Override
    public void onEvent(Consumer<ChatEvent> listener) {
        listeners.add(listener);
    }

    /** Called by Redis for every event published by any replica. */
    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            deliver(mapper.readValue(message.getBody(), ChatEvent.class));
        } catch (java.io.IOException e) {
            log.warn("Ignoring an event that could not be read: {}", e.getMessage());
        }
    }

    private void deliver(ChatEvent event) {
        listeners.forEach(listener -> listener.accept(event));
    }
}
