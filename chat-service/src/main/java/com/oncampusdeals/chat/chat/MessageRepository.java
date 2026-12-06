package com.oncampusdeals.chat.chat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    /** The newest messages of a chat. */
    List<Message> findByChatIdOrderByCreatedAtDesc(UUID chatId, Pageable pageable);

    /** Older messages: everything before the oldest one the browser already has. */
    List<Message> findByChatIdAndCreatedAtBeforeOrderByCreatedAtDesc(UUID chatId, Instant before, Pageable pageable);
}
