package com.oncampusdeals.chat.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.oncampusdeals.chat.EmbeddedDb;

/**
 * The chat queries on a real PostgreSQL. Also proves the entities match the Flyway migration
 * (Hibernate validates the schema when the context starts).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ChatRepositoryPersistenceTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        EmbeddedDb.connect(registry);
    }

    @Autowired
    private ChatRepository chats;
    @Autowired
    private MessageRepository messages;

    private final UUID buyer = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();
    private final Instant t0 = Instant.parse("2026-01-01T10:00:00Z");

    private Chat newChat(UUID listing, UUID sellerId, UUID buyerId, Instant at) {
        return chats.saveAndFlush(Chat.start(listing, sellerId, ListingStatus.ACTIVE, buyerId, at));
    }

    private Message say(Chat chat, UUID sender, String text, Instant at) {
        Message message = chat.post(sender, MessageText.of(text), ListingStatus.ACTIVE, at);
        chats.saveAndFlush(chat);
        return messages.saveAndFlush(message);
    }

    @Test
    void aBuyerCanOnlyHaveOneChatPerListing() {
        UUID listing = UUID.randomUUID();
        newChat(listing, seller, buyer, t0);

        assertThatThrownBy(() -> newChat(listing, seller, buyer, t0.plusSeconds(5)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theSameBuyerCanChatOnDifferentListingsAndTwoBuyersOnOne() {
        UUID listing = UUID.randomUUID();
        UUID otherListing = UUID.randomUUID();
        UUID otherBuyer = UUID.randomUUID();
        newChat(listing, seller, buyer, t0);

        newChat(otherListing, seller, buyer, t0);
        newChat(listing, seller, otherBuyer, t0);

        // Checked one by one: other test classes share this database, so the total is not ours to count.
        assertThat(chats.findByListingIdAndBuyerId(listing, buyer)).isPresent();
        assertThat(chats.findByListingIdAndBuyerId(otherListing, buyer)).isPresent();
        assertThat(chats.findByListingIdAndBuyerId(listing, otherBuyer)).isPresent();
    }

    @Test
    void anExistingChatIsFoundByListingAndBuyer() {
        UUID listing = UUID.randomUUID();
        Chat chat = newChat(listing, seller, buyer, t0);

        assertThat(chats.findByListingIdAndBuyerId(listing, buyer)).map(Chat::getId).contains(chat.getId());
        assertThat(chats.findByListingIdAndBuyerId(listing, seller)).isEmpty();
    }

    @Test
    void myChatsCoverBothRolesAndComeMostRecentFirst() {
        Chat bought = newChat(UUID.randomUUID(), seller, buyer, t0);                          // I am the buyer
        Chat sold = newChat(UUID.randomUUID(), buyer, UUID.randomUUID(), t0.plusSeconds(10));    // I am the seller
        Chat quiet = newChat(UUID.randomUUID(), seller, buyer, t0.plusSeconds(20));              // no messages yet
        newChat(UUID.randomUUID(), seller, UUID.randomUUID(), t0);                               // not mine
        say(bought, seller, "latest news", t0.plusSeconds(100));

        Page<Chat> mine = chats.findForUser(buyer, PageRequest.of(0, 10));

        assertThat(mine.getTotalElements()).isEqualTo(3);
        assertThat(mine.getContent()).extracting(Chat::getId)
                .containsExactly(bought.getId(), quiet.getId(), sold.getId());
    }

    @Test
    void myChatsArePaged() {
        for (int i = 0; i < 5; i++) {
            newChat(UUID.randomUUID(), seller, buyer, t0.plusSeconds(i));
        }

        Page<Chat> second = chats.findForUser(buyer, PageRequest.of(1, 2));

        assertThat(second.getTotalElements()).isEqualTo(5);
        assertThat(second.getContent()).hasSize(2);
    }

    @Test
    void historyIsNewestFirstAndOlderPagesContinueWithoutRepeats() {
        Chat chat = newChat(UUID.randomUUID(), seller, buyer, t0);
        for (int i = 1; i <= 5; i++) {
            say(chat, i % 2 == 0 ? seller : buyer, "message " + i, t0.plusSeconds(i * 10L));
        }

        List<Message> newest = messages.findByChatIdOrderByCreatedAtDesc(chat.getId(), PageRequest.of(0, 2));
        Instant oldestShown = newest.get(newest.size() - 1).getCreatedAt();
        List<Message> older = messages.findByChatIdAndCreatedAtBeforeOrderByCreatedAtDesc(chat.getId(), oldestShown,
                PageRequest.of(0, 2));
        Instant oldestNow = older.get(older.size() - 1).getCreatedAt();
        List<Message> oldest = messages.findByChatIdAndCreatedAtBeforeOrderByCreatedAtDesc(chat.getId(), oldestNow,
                PageRequest.of(0, 2));

        assertThat(newest).extracting(Message::getBody).containsExactly("message 5", "message 4");
        assertThat(older).extracting(Message::getBody).containsExactly("message 3", "message 2");
        assertThat(oldest).extracting(Message::getBody).containsExactly("message 1");
    }

    @Test
    void aMessageComesBackWithTheSameTimeItWasSentWith() {
        Chat chat = newChat(UUID.randomUUID(), seller, buyer, t0);
        Message sent = say(chat, buyer, "hi", Instant.parse("2026-01-01T10:00:00.123456789Z"));

        Message loaded = messages.findById(sent.getId()).orElseThrow();

        assertThat(loaded.getCreatedAt()).isEqualTo(sent.getCreatedAt());
    }

    @Test
    void aMessageOfTheMaximumLengthIsStored() {
        Chat chat = newChat(UUID.randomUUID(), seller, buyer, t0);

        Message stored = say(chat, buyer, "x".repeat(2000), t0);

        assertThat(messages.findById(stored.getId()).orElseThrow().getBody()).hasSize(2000);
    }

    @Test
    void theChatRemembersWhatWasSaidLast() {
        Chat chat = newChat(UUID.randomUUID(), seller, buyer, t0);
        say(chat, buyer, "first", t0.plusSeconds(1));
        Message last = say(chat, seller, "second", t0.plusSeconds(2));

        Chat loaded = chats.findById(chat.getId()).orElseThrow();

        assertThat(loaded.getLastMessagePreview()).isEqualTo("second");
        assertThat(loaded.getLastMessageAt()).isEqualTo(last.getCreatedAt());
    }

    @Test
    void unreadCountsOnlyTheOtherPersonsMessagesAfterTheReadMarker() {
        Chat first = newChat(UUID.randomUUID(), seller, buyer, t0);
        say(first, buyer, "Is it available?", t0.plusSeconds(1));
        say(first, seller, "Yes", t0.plusSeconds(2));
        say(first, seller, "Come at 5", t0.plusSeconds(3));
        Chat second = newChat(UUID.randomUUID(), seller, buyer, t0);
        say(second, seller, "Still interested?", t0.plusSeconds(4));

        // The buyer read the first chat up to "Yes"; the seller wrote last everywhere.
        first.markRead(buyer, t0.plusSeconds(2));
        chats.saveAndFlush(first);

        assertThat(messages.countUnreadFor(buyer)).isEqualTo(2);     // "Come at 5" and "Still interested?"
        assertThat(messages.countUnreadFor(seller)).isZero();        // the buyer's question came before the seller replied
        assertThat(messages.countByChatIdAndSenderIdNotAndCreatedAtAfter(first.getId(), buyer, t0.plusSeconds(2))).isEqualTo(1);
        assertThat(messages.countByChatIdAndSenderIdNot(second.getId(), buyer)).isEqualTo(1);
    }
}
