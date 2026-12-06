package com.oncampusdeals.chat.chat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "messages")
public class Message {

    @Id
    private UUID id;

    @Column(name = "chat_id")
    private UUID chatId;

    @Column(name = "sender_id")
    private UUID senderId;

    private String body;

    @Column(name = "created_at")
    private Instant createdAt;

    protected Message() {
        // for JPA
    }

    Message(UUID chatId, UUID senderId, MessageText text, Instant now) {
        this.id = UUID.randomUUID();
        this.chatId = chatId;
        this.senderId = senderId;
        this.body = text.value();
        // The database keeps microseconds. Cutting here means the time we send to the browser is
        // exactly the time stored, which keeps "load older messages" from repeating a message.
        this.createdAt = now.truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() {
        return id;
    }

    public UUID getChatId() {
        return chatId;
    }

    public UUID getSenderId() {
        return senderId;
    }

    public String getBody() {
        return body;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
