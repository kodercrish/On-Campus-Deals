package com.oncampusdeals.chat.chat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.http.HttpStatus;

import com.oncampusdeals.chat.common.ApiException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One conversation between a buyer and the owner of a listing. It guards its own rules:
 * you cannot chat on your own listing, only the two people can take part, and nothing new
 * can be sent unless the listing is ACTIVE.
 */
@Entity
@Table(name = "chats")
public class Chat {

    private static final int PREVIEW_LENGTH = 200;

    @Id
    private UUID id;

    @Column(name = "listing_id")
    private UUID listingId;

    @Column(name = "buyer_id")
    private UUID buyerId;

    @Column(name = "seller_id")
    private UUID sellerId;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    @Column(name = "last_message_preview")
    private String lastMessagePreview;

    // Up to when each side has read the chat; null = nothing read yet.
    @Column(name = "buyer_last_read_at")
    private Instant buyerLastReadAt;

    @Column(name = "seller_last_read_at")
    private Instant sellerLastReadAt;

    protected Chat() {
        // for JPA
    }

    /** A buyer opens a chat with the listing's owner. Not on your own listing, not on a closed one. */
    public static Chat start(UUID listingId, UUID sellerId, ListingStatus listingStatus, UUID buyerId, Instant now) {
        if (buyerId.equals(sellerId)) {
            throw new ApiException(HttpStatus.CONFLICT, "OWN_LISTING", "You cannot chat on your own listing");
        }
        if (listingStatus != ListingStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "LISTING_UNAVAILABLE", "This listing is no longer available");
        }
        Chat chat = new Chat();
        chat.id = UUID.randomUUID();
        chat.listingId = listingId;
        chat.buyerId = buyerId;
        chat.sellerId = sellerId;
        chat.createdAt = now.truncatedTo(ChronoUnit.MICROS);
        return chat;
    }

    /** Adds a message from one of the two people, if the listing is still ACTIVE. */
    public Message post(UUID senderId, MessageText text, ListingStatus listingStatus, Instant now) {
        requireParticipant(senderId);
        if (!isOpen(listingStatus)) {
            throw new ApiException(HttpStatus.CONFLICT, "CHAT_CLOSED", "This listing is no longer available");
        }
        Message message = new Message(id, senderId, text, now);
        this.lastMessageAt = message.getCreatedAt();
        String body = text.value();
        this.lastMessagePreview = body.length() <= PREVIEW_LENGTH ? body : body.substring(0, PREVIEW_LENGTH);
        markRead(senderId, message.getCreatedAt());     // whoever writes has seen everything before it
        return message;
    }

    /**
     * Whether new messages are allowed. "Read-only" is never stored: it follows the listing,
     * so a relisted item's chats reopen on their own.
     */
    public boolean isOpen(ListingStatus listingStatus) {
        return listingStatus == ListingStatus.ACTIVE;
    }

    public void requireParticipant(UUID userId) {
        if (!buyerId.equals(userId) && !sellerId.equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_PARTICIPANT", "This is not your chat");
        }
    }

    /** The user has seen the chat up to this moment. Never moves backwards. */
    public void markRead(UUID userId, Instant now) {
        requireParticipant(userId);
        Instant at = now.truncatedTo(ChronoUnit.MICROS);
        if (buyerId.equals(userId)) {
            buyerLastReadAt = buyerLastReadAt == null || at.isAfter(buyerLastReadAt) ? at : buyerLastReadAt;
        } else {
            sellerLastReadAt = sellerLastReadAt == null || at.isAfter(sellerLastReadAt) ? at : sellerLastReadAt;
        }
    }

    /** Up to when this user has read the chat, or null if never. */
    public Instant lastReadBy(UUID userId) {
        return buyerId.equals(userId) ? buyerLastReadAt : sellerLastReadAt;
    }

    /** The person on the other side of the conversation. */
    public UUID otherParty(UUID userId) {
        return buyerId.equals(userId) ? sellerId : buyerId;
    }

    public UUID getId() {
        return id;
    }

    public UUID getListingId() {
        return listingId;
    }

    public UUID getBuyerId() {
        return buyerId;
    }

    public UUID getSellerId() {
        return sellerId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastMessageAt() {
        return lastMessageAt;
    }

    public String getLastMessagePreview() {
        return lastMessagePreview;
    }
}
