package com.oncampusdeals.chat.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import com.oncampusdeals.chat.common.ApiException;
import com.oncampusdeals.chat.integration.ChatEvent;
import com.oncampusdeals.chat.integration.ListingDirectory;
import com.oncampusdeals.chat.integration.ListingInfo;
import com.oncampusdeals.chat.integration.MessageBroker;
import com.oncampusdeals.chat.integration.UserDirectory;

class ChatServiceTest {

    private final Instant now = Instant.parse("2026-01-01T10:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);

    private final ChatRepository chats = mock(ChatRepository.class);
    private final MessageRepository messages = mock(MessageRepository.class);
    private final ListingDirectory listings = mock(ListingDirectory.class);
    private final UserDirectory users = mock(UserDirectory.class);
    private final MessageBroker broker = mock(MessageBroker.class);
    private final ChatService service = new ChatService(chats, messages, listings, users, broker, runDirectly(), clock);

    private final UUID buyer = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final UUID listingId = UUID.randomUUID();

    /** A transaction template that just runs the code (there is no database here). */
    private static TransactionTemplate runDirectly() {
        return new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(null);
            }
        };
    }

    private ListingInfo listing(ListingStatus status) {
        return new ListingInfo(listingId, seller, "Physics book", status, "https://img/1");
    }

    private Chat existingChat() {
        return Chat.start(listingId, seller, ListingStatus.ACTIVE, buyer, now);
    }

    // ---- opening a chat ----

    @Test
    void openingCreatesTheChatWhenThereIsNone() {
        when(listings.find(listingId)).thenReturn(Optional.of(listing(ListingStatus.ACTIVE)));
        when(chats.findByListingIdAndBuyerId(listingId, buyer)).thenReturn(Optional.empty());
        when(chats.saveAndFlush(any(Chat.class))).thenAnswer(call -> call.getArgument(0));
        when(users.namesOf(any())).thenReturn(Map.of(seller, "Asha"));

        ChatView view = service.openChat(buyer, listingId);

        assertThat(view.listing().title()).isEqualTo("Physics book");
        assertThat(view.otherUser().name()).isEqualTo("Asha");
        assertThat(view.canSend()).isTrue();
        verify(chats).saveAndFlush(any(Chat.class));
    }

    @Test
    void openingAgainReturnsTheSameChatEvenIfTheListingIsSoldByNow() {
        Chat chat = existingChat();
        when(listings.find(listingId)).thenReturn(Optional.of(listing(ListingStatus.SOLD)));
        when(chats.findByListingIdAndBuyerId(listingId, buyer)).thenReturn(Optional.of(chat));
        when(users.namesOf(any())).thenReturn(Map.of());

        ChatView view = service.openChat(buyer, listingId);

        assertThat(view.id()).isEqualTo(chat.getId());
        assertThat(view.canSend()).isFalse();
        assertThat(view.otherUser().name()).isEqualTo("Campus user");   // auth-service had no answer
        verify(chats, never()).saveAndFlush(any());
    }

    @Test
    void theOwnerCannotOpenAChatOnTheirOwnListing() {
        when(listings.find(listingId)).thenReturn(Optional.of(listing(ListingStatus.ACTIVE)));
        when(chats.findByListingIdAndBuyerId(listingId, seller)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.openChat(seller, listingId))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("OWN_LISTING"));
    }

    @Test
    void openingAChatOnAnUnknownListingIsNotFound() {
        when(listings.find(listingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.openChat(buyer, listingId))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void twoRequestsOpeningTheSameChatAtOnceEndUpWithOneChat() {
        Chat winner = existingChat();
        when(listings.find(listingId)).thenReturn(Optional.of(listing(ListingStatus.ACTIVE)));
        when(chats.findByListingIdAndBuyerId(listingId, buyer)).thenReturn(Optional.empty(), Optional.of(winner));
        when(chats.saveAndFlush(any(Chat.class))).thenThrow(new DataIntegrityViolationException("uq_chat_listing_buyer"));
        when(users.namesOf(any())).thenReturn(Map.of());

        assertThat(service.openChat(buyer, listingId).id()).isEqualTo(winner.getId());
    }

    // ---- sending ----

    @Test
    void aSentMessageIsSavedAndPublishedWithTheSendersOwnId() {
        Chat chat = existingChat();
        when(chats.findById(chat.getId())).thenReturn(Optional.of(chat));
        when(listings.find(listingId)).thenReturn(Optional.of(listing(ListingStatus.ACTIVE)));
        when(messages.save(any(Message.class))).thenAnswer(call -> call.getArgument(0));

        MessageView sent = service.sendMessage(chat.getId(), buyer, "  Is it available?  ", "c-17");

        assertThat(sent.text()).isEqualTo("Is it available?");
        assertThat(sent.senderId()).isEqualTo(buyer);
        ArgumentCaptor<ChatEvent> event = ArgumentCaptor.forClass(ChatEvent.class);
        verify(broker).publish(event.capture());
        assertThat(event.getValue().chatId()).isEqualTo(chat.getId());
        assertThat(event.getValue().buyerId()).isEqualTo(buyer);
        assertThat(event.getValue().sellerId()).isEqualTo(seller);
        assertThat(event.getValue().message()).isEqualTo(sent);
        assertThat(event.getValue().clientMessageId()).isEqualTo("c-17");
    }

    @Test
    void nothingIsSavedOrPublishedOnAClosedChat() {
        Chat chat = existingChat();
        when(chats.findById(chat.getId())).thenReturn(Optional.of(chat));
        when(listings.find(listingId)).thenReturn(Optional.of(listing(ListingStatus.SOLD)));

        assertThatThrownBy(() -> service.sendMessage(chat.getId(), buyer, "hello?", "c-1"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("CHAT_CLOSED"));

        verify(messages, never()).save(any());
        verify(broker, never()).publish(any());
    }

    @Test
    void aListingMarketplaceDoesNotKnowAnymoreClosesTheChat() {
        Chat chat = existingChat();
        when(chats.findById(chat.getId())).thenReturn(Optional.of(chat));
        when(listings.find(listingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sendMessage(chat.getId(), buyer, "hello?", null))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("CHAT_CLOSED"));
    }

    @Test
    void aStrangerIsTurnedAwayBeforeMarketplaceIsEvenAsked() {
        Chat chat = existingChat();
        when(chats.findById(chat.getId())).thenReturn(Optional.of(chat));

        assertThatThrownBy(() -> service.sendMessage(chat.getId(), stranger, "hi", null))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        verify(listings, never()).find(any());
    }

    @Test
    void anInvalidMessageIsRefusedFirstOfAll() {
        assertThatThrownBy(() -> service.sendMessage(UUID.randomUUID(), buyer, "   ", null))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("INVALID_MESSAGE"));

        verify(chats, never()).findById(any());
    }

    @Test
    void sendingToAChatThatDoesNotExistIsNotFound() {
        UUID missing = UUID.randomUUID();
        when(chats.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sendMessage(missing, buyer, "hi", null))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("CHAT_NOT_FOUND"));
    }

    // ---- reading ----

    @Test
    void historyStartsWithTheNewestMessages() {
        Chat chat = existingChat();
        Message hello = chat.post(buyer, MessageText.of("hello"), ListingStatus.ACTIVE, now);
        when(chats.findById(chat.getId())).thenReturn(Optional.of(chat));
        when(messages.findByChatIdOrderByCreatedAtDesc(eq(chat.getId()), any(Pageable.class))).thenReturn(List.of(hello));

        List<MessageView> history = service.history(chat.getId(), seller, null, 0);

        assertThat(history).extracting(MessageView::text).containsExactly("hello");
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(messages).findByChatIdOrderByCreatedAtDesc(eq(chat.getId()), page.capture());
        assertThat(page.getValue().getPageSize()).isEqualTo(30);   // the default
    }

    @Test
    void olderMessagesAreLoadedWithTheBeforeTimeAndTheLimitIsCapped() {
        Chat chat = existingChat();
        Instant before = Instant.parse("2026-01-01T09:00:00Z");
        when(chats.findById(chat.getId())).thenReturn(Optional.of(chat));
        when(messages.findByChatIdAndCreatedAtBeforeOrderByCreatedAtDesc(eq(chat.getId()), eq(before), any(Pageable.class)))
                .thenReturn(List.of());

        service.history(chat.getId(), buyer, before, 5000);

        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(messages).findByChatIdAndCreatedAtBeforeOrderByCreatedAtDesc(eq(chat.getId()), eq(before), page.capture());
        assertThat(page.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    void aStrangerCannotReadTheHistory() {
        Chat chat = existingChat();
        when(chats.findById(chat.getId())).thenReturn(Optional.of(chat));

        assertThatThrownBy(() -> service.history(chat.getId(), stranger, null, 10))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("NOT_PARTICIPANT"));
    }

    @Test
    void myChatsShowTheOtherPersonAndWhetherEachChatIsOpen() {
        Chat open = existingChat();
        UUID otherListing = UUID.randomUUID();
        Chat closed = Chat.start(otherListing, seller, ListingStatus.ACTIVE, buyer, now);
        when(chats.findForUser(eq(buyer), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(open, closed), PageRequest.of(0, 20), 2));
        when(listings.findAll(List.of(listingId, otherListing))).thenReturn(Map.of(
                listingId, listing(ListingStatus.ACTIVE),
                otherListing, new ListingInfo(otherListing, seller, "Old lamp", ListingStatus.SOLD, null)));
        when(users.namesOf(List.of(seller))).thenReturn(Map.of(seller, "Asha"));

        PageResponse<ChatView> page = service.myChats(buyer, 0);

        assertThat(page.totalItems()).isEqualTo(2);
        assertThat(page.items()).extracting(view -> view.listing().title()).containsExactly("Physics book", "Old lamp");
        assertThat(page.items()).extracting(ChatView::canSend).containsExactly(true, false);
        assertThat(page.items()).extracting(view -> view.otherUser().name()).containsOnly("Asha");
    }

    @Test
    void aChatWhoseListingIsGoneIsShownAsUnavailable() {
        Chat chat = existingChat();
        when(chats.findById(chat.getId())).thenReturn(Optional.of(chat));
        when(listings.findAll(List.of(listingId))).thenReturn(Map.of());
        when(users.namesOf(any())).thenReturn(Map.of());

        ChatView view = service.getChat(chat.getId(), buyer);

        assertThat(view.listing().status()).isEqualTo(ListingStatus.REMOVED);
        assertThat(view.canSend()).isFalse();
    }

    @Test
    void myChatsSayHowManyMessagesAreUnread() {
        Chat neverOpened = Chat.start(listingId, seller, ListingStatus.ACTIVE, buyer, clock.instant());
        Chat readBefore = Chat.start(UUID.randomUUID(), seller, ListingStatus.ACTIVE, buyer, clock.instant());
        readBefore.markRead(buyer, clock.instant());
        when(chats.findForUser(eq(buyer), any())).thenReturn(new PageImpl<>(List.of(neverOpened, readBefore)));
        when(listings.findAll(any())).thenReturn(Map.of());
        when(users.namesOf(any())).thenReturn(Map.of());
        when(messages.countByChatIdAndSenderIdNot(neverOpened.getId(), buyer)).thenReturn(3L);
        when(messages.countByChatIdAndSenderIdNotAndCreatedAtAfter(eq(readBefore.getId()), eq(buyer), any())).thenReturn(1L);

        var page = service.myChats(buyer, 0);

        assertThat(page.items()).extracting(ChatView::unreadCount).containsExactly(3L, 1L);
    }

    @Test
    void openingAChatMarksItRead() {
        Chat chat = Chat.start(listingId, seller, ListingStatus.ACTIVE, buyer, clock.instant());
        when(chats.findById(chat.getId())).thenReturn(Optional.of(chat));

        service.markRead(chat.getId(), seller);

        assertThat(chat.lastReadBy(seller)).isEqualTo(clock.instant());
    }

    @Test
    void someoneOutsideTheChatCannotMarkItRead() {
        Chat chat = Chat.start(listingId, seller, ListingStatus.ACTIVE, buyer, clock.instant());
        when(chats.findById(chat.getId())).thenReturn(Optional.of(chat));

        assertThatThrownBy(() -> service.markRead(chat.getId(), stranger)).isInstanceOf(ApiException.class);
    }
}
