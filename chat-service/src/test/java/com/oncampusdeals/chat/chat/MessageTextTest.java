package com.oncampusdeals.chat.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.oncampusdeals.chat.common.ApiException;

class MessageTextTest {

    @Test
    void textIsTrimmed() {
        assertThat(MessageText.of("  Is it still available?  \n").value()).isEqualTo("Is it still available?");
    }

    @Test
    void oneCharacterAnd2000CharactersAreAllowed() {
        assertThat(MessageText.of("k").value()).isEqualTo("k");
        assertThat(MessageText.of("x".repeat(2000)).value()).hasSize(2000);
    }

    @Test
    void emptyBlankOrMissingTextIsRefused() {
        assertInvalid(null);
        assertInvalid("");
        assertInvalid("   \n\t ");
    }

    @Test
    void moreThan2000CharactersIsRefused() {
        assertInvalid("x".repeat(2001));
    }

    @Test
    void whitespaceAroundAMaxLengthMessageDoesNotCount() {
        assertThat(MessageText.of("  " + "x".repeat(2000) + "  ").value()).hasSize(2000);
    }

    private static void assertInvalid(String raw) {
        assertThatThrownBy(() -> MessageText.of(raw))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("INVALID_MESSAGE"));
    }
}
