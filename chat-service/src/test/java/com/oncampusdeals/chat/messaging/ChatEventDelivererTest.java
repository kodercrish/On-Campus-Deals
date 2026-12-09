package com.oncampusdeals.chat.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.WebSocketSession;

import com.oncampusdeals.chat.chat.MessageView;
import com.oncampusdeals.chat.integration.ChatEvent;
import com.oncampusdeals.chat.integration.LocalMessageBroker;

class ChatEventDelivererTest {

    private final LocalMessageBroker broker = new LocalMessageBroker();
    private final SessionRegistry registry = new SessionRegistry();
    private final FrameSender sender = mock(FrameSender.class);

    private final UUID buyer = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final UUID chatId = UUID.randomUUID();

    private final WebSocketSession buyerTab1 = mock(WebSocketSession.class);
    private final WebSocketSession buyerTab2 = mock(WebSocketSession.class);
    private final WebSocketSession sellerTab = mock(WebSocketSession.class);
    private final WebSocketSession strangerTab = mock(WebSocketSession.class);

    private ChatEvent eventFromBuyer() {
        MessageView message = new MessageView(UUID.randomUUID(), buyer, "hello", Instant.parse("2026-01-01T10:00:00Z"));
        return new ChatEvent(chatId, buyer, seller, message, "c-17");
    }

    private void setUp() {
        new ChatEventDeliverer(broker, registry, sender);
        registry.add(buyer, buyerTab1);
        registry.add(buyer, buyerTab2);
        registry.add(seller, sellerTab);
        registry.add(stranger, strangerTab);
    }

    @Test
    void everyOpenTabOfBothPeopleGetsTheMessage() {
        setUp();

        broker.publish(eventFromBuyer());

        verify(sender).send(org.mockito.ArgumentMatchers.eq(buyerTab1), any(ServerFrame.class));
        verify(sender).send(org.mockito.ArgumentMatchers.eq(buyerTab2), any(ServerFrame.class));
        verify(sender).send(org.mockito.ArgumentMatchers.eq(sellerTab), any(ServerFrame.class));
    }

    @Test
    void someoneElseConnectedToTheSameReplicaGetsNothing() {
        setUp();

        broker.publish(eventFromBuyer());

        verify(sender, never()).send(org.mockito.ArgumentMatchers.eq(strangerTab), any(ServerFrame.class));
    }

    @Test
    void onlyTheSenderGetsTheirOwnClientMessageIdBack() {
        setUp();

        broker.publish(eventFromBuyer());

        ArgumentCaptor<ServerFrame> toBuyer = ArgumentCaptor.forClass(ServerFrame.class);
        ArgumentCaptor<ServerFrame> toSeller = ArgumentCaptor.forClass(ServerFrame.class);
        verify(sender).send(org.mockito.ArgumentMatchers.eq(buyerTab1), toBuyer.capture());
        verify(sender).send(org.mockito.ArgumentMatchers.eq(sellerTab), toSeller.capture());
        assertThat(((ServerFrame.MessageFrame) toBuyer.getValue()).clientMessageId()).isEqualTo("c-17");
        assertThat(((ServerFrame.MessageFrame) toSeller.getValue()).clientMessageId()).isNull();
        assertThat(((ServerFrame.MessageFrame) toSeller.getValue()).message().text()).isEqualTo("hello");
        assertThat(((ServerFrame.MessageFrame) toSeller.getValue()).chatId()).isEqualTo(chatId);
    }

    @Test
    void aClosedTabIsNoLongerSentTo() {
        setUp();
        registry.remove(buyer, buyerTab2);

        broker.publish(eventFromBuyer());

        verify(sender, never()).send(org.mockito.ArgumentMatchers.eq(buyerTab2), any(ServerFrame.class));
        verify(sender).send(org.mockito.ArgumentMatchers.eq(buyerTab1), any(ServerFrame.class));
    }

    @Test
    void aMessageForPeopleNotConnectedHereIsSimplyIgnored() {
        new ChatEventDeliverer(broker, registry, sender);   // nobody connected on this replica

        broker.publish(eventFromBuyer());

        verify(sender, never()).send(any(), any());
    }
}
