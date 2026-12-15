package com.oncampusdeals.chat.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.oncampusdeals.chat.common.ApiException;

class ChatTest {

    private final UUID listing = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();
    private final UUID buyer = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-01-01T10:00:00.123456789Z");

    private Chat chat() {
        return Chat.start(listing, seller, ListingStatus.ACTIVE, buyer, now);
    }

    // ---- starting a chat ----

    @Test
    void aBuyerCanStartAChatOnAnActiveListing() {
        Chat chat = chat();

        assertThat(chat.getListingId()).isEqualTo(listing);
        assertThat(chat.getBuyerId()).isEqualTo(buyer);
        assertThat(chat.getSellerId()).isEqualTo(seller);
        assertThat(chat.getLastMessageAt()).isNull();
    }

    @Test
    void youCannotChatOnYourOwnListing() {
        assertConflict(() -> Chat.start(listing, seller, ListingStatus.ACTIVE, seller, now), "OWN_LISTING");
    }

    @Test
    void aSoldOrRemovedListingCannotStartANewChat() {
        assertConflict(() -> Chat.start(listing, seller, ListingStatus.SOLD, buyer, now), "LISTING_UNAVAILABLE");
        assertConflict(() -> Chat.start(listing, seller, ListingStatus.REMOVED, buyer, now), "LISTING_UNAVAILABLE");
    }

    // ---- posting ----

    @Test
    void bothPeopleCanPostAndTheChatRemembersTheLastMessage() {
        Chat chat = chat();

        Message first = chat.post(buyer, MessageText.of("Is it available?"), ListingStatus.ACTIVE, now);
        Message second = chat.post(seller, MessageText.of("Yes, come by at 5"), ListingStatus.ACTIVE, now.plusSeconds(60));

        assertThat(first.getSenderId()).isEqualTo(buyer);
        assertThat(first.getChatId()).isEqualTo(chat.getId());
        assertThat(second.getBody()).isEqualTo("Yes, come by at 5");
        assertThat(chat.getLastMessagePreview()).isEqualTo("Yes, come by at 5");
        assertThat(chat.getLastMessageAt()).isEqualTo(second.getCreatedAt());
    }

    @Test
    void timesAreKeptToTheMicrosecondTheDatabaseStores() {
        Message message = chat().post(buyer, MessageText.of("hi"), ListingStatus.ACTIVE, now);

        assertThat(message.getCreatedAt()).isEqualTo(Instant.parse("2026-01-01T10:00:00.123456Z"));
    }

    @Test
    void aLongMessageHasAShortPreview() {
        Chat chat = chat();

        chat.post(buyer, MessageText.of("x".repeat(1500)), ListingStatus.ACTIVE, now);

        assertThat(chat.getLastMessagePreview()).hasSize(200);
    }

    @Test
    void onlyTheTwoPeopleCanPost() {
        assertThatThrownBy(() -> chat().post(stranger, MessageText.of("hi"), ListingStatus.ACTIVE, now))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(e.getCode()).isEqualTo("NOT_PARTICIPANT");
                });
    }

    @Test
    void nothingNewCanBePostedOnceTheListingIsNotActive() {
        Chat chat = chat();

        assertConflict(() -> chat.post(buyer, MessageText.of("hi"), ListingStatus.SOLD, now), "CHAT_CLOSED");
        assertConflict(() -> chat.post(seller, MessageText.of("hi"), ListingStatus.REMOVED, now), "CHAT_CLOSED");
        assertThat(chat.getLastMessageAt()).isNull();
    }

    @Test
    void aRelistedItemReopensItsChatsWithoutAnyExtraCode() {
        Chat chat = chat();

        assertThat(chat.isOpen(ListingStatus.SOLD)).isFalse();
        assertThat(chat.isOpen(ListingStatus.ACTIVE)).isTrue();
        assertThat(chat.post(buyer, MessageText.of("still there?"), ListingStatus.ACTIVE, now)).isNotNull();
    }

    // ---- people ----

    @Test
    void eachPersonSeesTheOtherAsTheOtherParty() {
        Chat chat = chat();

        assertThat(chat.otherParty(buyer)).isEqualTo(seller);
        assertThat(chat.otherParty(seller)).isEqualTo(buyer);
    }

    private static void assertConflict(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getCode()).isEqualTo(code);
                });
    }

    @Test
    void writingMarksTheChatReadForTheWriterOnly() {
        Chat chat = Chat.start(UUID.randomUUID(), seller, ListingStatus.ACTIVE, buyer, now);

        Message message = chat.post(buyer, MessageText.of("Hi"), ListingStatus.ACTIVE, now.plusSeconds(10));

        assertThat(chat.lastReadBy(buyer)).isEqualTo(message.getCreatedAt());
        assertThat(chat.lastReadBy(seller)).isNull();
    }

    @Test
    void theReadMarkerNeverMovesBackwards() {
        Chat chat = Chat.start(UUID.randomUUID(), seller, ListingStatus.ACTIVE, buyer, now);

        chat.markRead(seller, now.plusSeconds(60));
        chat.markRead(seller, now.plusSeconds(30));

        assertThat(chat.lastReadBy(seller)).isEqualTo(now.plusSeconds(60).truncatedTo(java.time.temporal.ChronoUnit.MICROS));
    }

    @Test
    void onlyThePeopleInTheChatCanMarkItRead() {
        Chat chat = Chat.start(UUID.randomUUID(), seller, ListingStatus.ACTIVE, buyer, now);

        assertThatThrownBy(() -> chat.markRead(UUID.randomUUID(), now))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("NOT_PARTICIPANT"));
    }
}
