package com.oncampusdeals.chat.chat;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRepository extends JpaRepository<Chat, UUID> {

    Optional<Chat> findByListingIdAndBuyerId(UUID listingId, UUID buyerId);

    /** "My chats": every chat the user is in, most recently active first (a chat with no message yet counts from when it started). */
    @Query("select c from Chat c where c.buyerId = :userId or c.sellerId = :userId "
            + "order by coalesce(c.lastMessageAt, c.createdAt) desc, c.id")
    Page<Chat> findForUser(@Param("userId") UUID userId, Pageable pageable);
}
