package com.oncampusdeals.chat.chat;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.oncampusdeals.chat.common.ApiException;
import com.oncampusdeals.chat.integration.ChatEvent;
import com.oncampusdeals.chat.integration.ListingDirectory;
import com.oncampusdeals.chat.integration.ListingInfo;
import com.oncampusdeals.chat.integration.MessageBroker;
import com.oncampusdeals.chat.integration.UserDirectory;

/**
 * Everything you can do with chats. REST (ChatController) and WebSocket (SendMessageHandler)
 * both call {@link #sendMessage}, so every rule is checked in one place.
 */
@Service
public class ChatService {

    private static final int CHATS_PER_PAGE = 20;
    private static final int DEFAULT_HISTORY = 30;
    private static final int MAX_HISTORY = 100;

    private final ChatRepository chats;
    private final MessageRepository messages;
    private final ListingDirectory listings;
    private final UserDirectory users;
    private final MessageBroker broker;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public ChatService(ChatRepository chats, MessageRepository messages, ListingDirectory listings,
            UserDirectory users, MessageBroker broker, TransactionTemplate transaction, Clock clock) {
        this.chats = chats;
        this.messages = messages;
        this.listings = listings;
        this.users = users;
        this.broker = broker;
        this.transaction = transaction;
        this.clock = clock;
    }

    /** Opens a chat on a listing, or returns the one that already exists (so it is safe to call twice). */
    public ChatView openChat(UUID buyerId, UUID listingId) {
        ListingInfo listing = listings.find(listingId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found"));
        Chat chat = chats.findByListingIdAndBuyerId(listingId, buyerId)
                .orElseGet(() -> create(buyerId, listing));
        return toViews(List.of(chat), buyerId, Map.of(listingId, listing)).get(0);
    }

    /** A chat's header: the listing, the other person, and whether new messages are allowed. */
    public ChatView getChat(UUID chatId, UUID userId) {
        Chat chat = loadFor(chatId, userId);
        return toViews(List.of(chat), userId, listings.findAll(List.of(chat.getListingId()))).get(0);
    }

    /** "My chats": newest activity first. */
    public PageResponse<ChatView> myChats(UUID userId, int page) {
        Page<Chat> found = chats.findForUser(userId, PageRequest.of(Math.max(page, 0), CHATS_PER_PAGE));
        Map<UUID, ListingInfo> byListing = listings.findAll(found.getContent().stream().map(Chat::getListingId).toList());
        return PageResponse.of(found, toViews(found.getContent(), userId, byListing));
    }

    /**
     * History, newest first. Pass the time of the oldest message you already have as "before"
     * to get the page before it.
     */
    public List<MessageView> history(UUID chatId, UUID userId, Instant before, int limit) {
        loadFor(chatId, userId);
        PageRequest page = PageRequest.of(0, Math.min(Math.max(limit <= 0 ? DEFAULT_HISTORY : limit, 1), MAX_HISTORY));
        List<Message> found = before == null
                ? messages.findByChatIdOrderByCreatedAtDesc(chatId, page)
                : messages.findByChatIdAndCreatedAtBeforeOrderByCreatedAtDesc(chatId, before, page);
        return found.stream().map(MessageView::from).toList();
    }

    /**
     * Saves a message, then tells every replica about it.
     *
     * @param clientMessageId the sender's own id for the message, echoed back so the page can
     *                        turn its "sending..." bubble into "sent" (may be null)
     */
    public MessageView sendMessage(UUID chatId, UUID senderId, String rawText, String clientMessageId) {
        MessageText text = MessageText.of(rawText);
        Chat chat = loadFor(chatId, senderId);
        // Asked outside the transaction: no database connection is held while we wait for marketplace.
        ListingStatus status = listings.find(chat.getListingId()).map(ListingInfo::status).orElse(ListingStatus.REMOVED);

        Message saved = transaction.execute(tx -> {
            Chat current = chats.findById(chatId).orElseThrow(ChatService::notFound);
            Message message = current.post(senderId, text, status, clock.instant());
            return messages.save(message);
        });

        MessageView view = MessageView.from(saved);
        // The message is committed by now. If publishing fails, people still get it from the history.
        broker.publish(new ChatEvent(chatId, chat.getBuyerId(), chat.getSellerId(), view, clientMessageId));
        return view;
    }

    /** The user has the chat open and has seen everything in it. */
    public void markRead(UUID chatId, UUID userId) {
        transaction.executeWithoutResult(tx -> {
            Chat chat = loadFor(chatId, userId);
            chat.markRead(userId, clock.instant());
        });
    }

    /** All unread messages of the user, for the badge in the header. */
    public long unreadCount(UUID userId) {
        return messages.countUnreadFor(userId);
    }

    private long unreadIn(Chat chat, UUID userId) {
        Instant readUpTo = chat.lastReadBy(userId);
        return readUpTo == null
                ? messages.countByChatIdAndSenderIdNot(chat.getId(), userId)
                : messages.countByChatIdAndSenderIdNotAndCreatedAtAfter(chat.getId(), userId, readUpTo);
    }

    private Chat create(UUID buyerId, ListingInfo listing) {
        Chat chat = Chat.start(listing.id(), listing.ownerId(), listing.status(), buyerId, clock.instant());
        try {
            return chats.saveAndFlush(chat);
        } catch (DataIntegrityViolationException e) {
            // Two requests opened the same chat at the same moment: use the one that won.
            return chats.findByListingIdAndBuyerId(listing.id(), buyerId).orElseThrow(() -> e);
        }
    }

    private Chat loadFor(UUID chatId, UUID userId) {
        Chat chat = chats.findById(chatId).orElseThrow(ChatService::notFound);
        chat.requireParticipant(userId);
        return chat;
    }

    private List<ChatView> toViews(List<Chat> found, UUID viewerId, Map<UUID, ListingInfo> byListing) {
        Map<UUID, String> names = users.namesOf(found.stream().map(chat -> chat.otherParty(viewerId)).distinct().toList());
        return found.stream().map(chat -> {
            ListingInfo info = byListing.get(chat.getListingId());
            ChatView.ListingView listing = info == null
                    ? new ChatView.ListingView(chat.getListingId(), "Listing no longer available", null, ListingStatus.REMOVED)
                    : new ChatView.ListingView(info.id(), info.title(), info.thumbnailUrl(), info.status());
            UUID other = chat.otherParty(viewerId);
            return new ChatView(chat.getId(), listing,
                    new ChatView.UserView(other, names.getOrDefault(other, UserDirectory.UNKNOWN_NAME)),
                    chat.getLastMessagePreview(), chat.getLastMessageAt(), chat.isOpen(listing.status()),
                    unreadIn(chat, viewerId));
        }).toList();
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "CHAT_NOT_FOUND", "Chat not found");
    }
}
