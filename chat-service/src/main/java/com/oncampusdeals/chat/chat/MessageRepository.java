package com.oncampusdeals.chat.chat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    /** The newest messages of a chat. */
    List<Message> findByChatIdOrderByCreatedAtDesc(UUID chatId, Pageable pageable);

    /** Messages from the other person that came after the given time (for the unread count). */
    long countByChatIdAndSenderIdNotAndCreatedAtAfter(UUID chatId, UUID readerId, Instant after);

    /** Every message from the other person (the reader has never opened the chat). */
    long countByChatIdAndSenderIdNot(UUID chatId, UUID readerId);

    /** Unread messages across all of the user's chats, for the badge in the header. */
    @Query("select count(m) from Message m, Chat c where m.chatId = c.id and m.senderId <> :userId and ("
            + "(c.buyerId = :userId and (c.buyerLastReadAt is null or m.createdAt > c.buyerLastReadAt)) or "
            + "(c.sellerId = :userId and (c.sellerLastReadAt is null or m.createdAt > c.sellerLastReadAt)))")
    long countUnreadFor(@Param("userId") UUID userId);

    /** Older messages: everything before the oldest one the browser already has. */
    List<Message> findByChatIdAndCreatedAtBeforeOrderByCreatedAtDesc(UUID chatId, Instant before, Pageable pageable);
}
