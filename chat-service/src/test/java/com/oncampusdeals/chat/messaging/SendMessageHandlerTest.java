package com.oncampusdeals.chat.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.oncampusdeals.chat.chat.ChatService;
import com.oncampusdeals.chat.common.ApiException;

class SendMessageHandlerTest {

    private final ChatService chatService = mock(ChatService.class);
    private final SendMessageHandler handler = new SendMessageHandler(chatService);
    private final FrameDispatcher dispatcher = new FrameDispatcher(List.of(handler));

    private final UUID user = UUID.randomUUID();
    private final UUID chatId = UUID.randomUUID();
    private final List<ServerFrame> replies = new ArrayList<>();

    @Test
    void aSendFrameGoesToTheChatServiceAndNeedsNoReply() {
        dispatcher.dispatch(user, new ClientFrame("SEND", chatId, "c-17", "hello"), replies::add);

        verify(chatService).sendMessage(chatId, user, "hello", "c-17");
        assertThat(replies).isEmpty();
    }

    @Test
    void aRuleViolationComesBackAsAnErrorFrameWithTheSendersId() {
        when(chatService.sendMessage(chatId, user, "hello", "c-17")).thenThrow(
                new ApiException(HttpStatus.CONFLICT, "CHAT_CLOSED", "This listing is no longer available"));

        dispatcher.dispatch(user, new ClientFrame("SEND", chatId, "c-17", "hello"), replies::add);

        assertThat(replies).containsExactly(
                ServerFrame.ErrorFrame.of("CHAT_CLOSED", "This listing is no longer available", "c-17"));
    }

    @Test
    void aSendFrameWithoutAChatIdIsInvalid() {
        dispatcher.dispatch(user, new ClientFrame("SEND", null, "c-1", "hello"), replies::add);

        assertThat(replies).singleElement().isInstanceOfSatisfying(ServerFrame.ErrorFrame.class,
                error -> assertThat(error.code()).isEqualTo("INVALID_FRAME"));
    }

    @Test
    void anUnexpectedFailureDoesNotLeakDetails() {
        when(chatService.sendMessage(any(), any(), any(), any())).thenThrow(new IllegalStateException("db exploded"));

        dispatcher.dispatch(user, new ClientFrame("SEND", chatId, "c-1", "hello"), replies::add);

        assertThat(replies).singleElement().isInstanceOfSatisfying(ServerFrame.ErrorFrame.class, error -> {
            assertThat(error.code()).isEqualTo("INTERNAL_ERROR");
            assertThat(error.message()).doesNotContain("db exploded");
        });
    }

    @Test
    void anUnknownFrameTypeIsAnError() {
        dispatcher.dispatch(user, new ClientFrame("TYPING", chatId, "c-1", null), replies::add);
        dispatcher.dispatch(user, new ClientFrame(null, chatId, null, null), replies::add);

        assertThat(replies).hasSize(2).allSatisfy(frame -> assertThat(frame)
                .isInstanceOfSatisfying(ServerFrame.ErrorFrame.class, e -> assertThat(e.code()).isEqualTo("UNKNOWN_FRAME")));
    }
}
