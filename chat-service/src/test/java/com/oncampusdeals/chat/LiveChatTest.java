package com.oncampusdeals.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.oncampusdeals.chat.chat.ListingStatus;
import com.oncampusdeals.chat.integration.ListingInfo;
import com.oncampusdeals.chat.integration.MarketplaceListingClient;
import com.oncampusdeals.chat.integration.UserDirectory;

/**
 * The real chat service, a real PostgreSQL and real WebSocket clients. Marketplace and auth are
 * replaced by stand-ins, and messages are carried by the local broker instead of Redis.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "chat.broker=local",
        "chat.listing-cache-ttl=0s"      // so a listing sold during a test is noticed at once
})
class LiveChatTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        EmbeddedDb.connect(registry);
    }

    @LocalServerPort
    private int port;
    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private ObjectMapper mapper;
    @MockitoBean
    private MarketplaceListingClient marketplace;
    @MockitoBean
    private UserDirectory users;

    private final UUID seller = UUID.randomUUID();
    private final UUID buyer = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final UUID listingId = UUID.randomUUID();
    private final AtomicReference<ListingStatus> listingStatus = new AtomicReference<>(ListingStatus.ACTIVE);

    @BeforeEach
    void standIns() {
        listingStatus.set(ListingStatus.ACTIVE);
        when(marketplace.findAll(any())).thenAnswer(call -> {
            Collection<UUID> ids = call.getArgument(0);
            return ids.contains(listingId)
                    ? Map.of(listingId, new ListingInfo(listingId, seller, "Physics book", listingStatus.get(), null))
                    : Map.of();
        });
        when(users.namesOf(any())).thenReturn(Map.of(seller, "Asha", buyer, "Ben"));
    }

    // ---- live messages ----

    @Test
    void aMessageSentOverTheSocketReachesBothPeopleLiveAndIsSaved() throws Exception {
        UUID chatId = openChat(buyer);
        BlockingQueue<String> buyerInbox = new LinkedBlockingQueue<>();
        BlockingQueue<String> sellerInbox = new LinkedBlockingQueue<>();
        WebSocketSession buyerSocket = connect(buyer, buyerInbox);
        WebSocketSession sellerSocket = connect(seller, sellerInbox);

        buyerSocket.sendMessage(new TextMessage(send(chatId, "c-1", "Is it still available?")));

        JsonNode forSeller = next(sellerInbox);
        JsonNode forBuyer = next(buyerInbox);
        assertThat(forSeller.get("type").asText()).isEqualTo("MESSAGE");
        assertThat(forSeller.get("chatId").asText()).isEqualTo(chatId.toString());
        assertThat(forSeller.get("message").get("text").asText()).isEqualTo("Is it still available?");
        assertThat(forSeller.get("message").get("senderId").asText()).isEqualTo(buyer.toString());
        assertThat(forSeller.get("clientMessageId").isNull()).isTrue();      // not the seller's id to know
        assertThat(forBuyer.get("clientMessageId").asText()).isEqualTo("c-1");   // so the bubble can turn to "sent"
        assertThat(forBuyer.get("message").get("id").asText()).isEqualTo(forSeller.get("message").get("id").asText());

        JsonNode history = get(seller, "/api/chats/" + chatId + "/messages");
        assertThat(history).hasSize(1);
        assertThat(history.get(0).get("text").asText()).isEqualTo("Is it still available?");

        buyerSocket.close();
        sellerSocket.close();
    }

    @Test
    void theSellerCanAnswerAndEveryOpenTabGetsIt() throws Exception {
        UUID chatId = openChat(buyer);
        BlockingQueue<String> buyerTab1 = new LinkedBlockingQueue<>();
        BlockingQueue<String> buyerTab2 = new LinkedBlockingQueue<>();
        BlockingQueue<String> sellerInbox = new LinkedBlockingQueue<>();
        connect(buyer, buyerTab1);
        connect(buyer, buyerTab2);
        WebSocketSession sellerSocket = connect(seller, sellerInbox);

        sellerSocket.sendMessage(new TextMessage(send(chatId, "s-1", "Yes, come by at 5")));

        assertThat(next(buyerTab1).get("message").get("text").asText()).isEqualTo("Yes, come by at 5");
        assertThat(next(buyerTab2).get("message").get("text").asText()).isEqualTo("Yes, come by at 5");
        assertThat(next(sellerInbox).get("clientMessageId").asText()).isEqualTo("s-1");
    }

    @Test
    void aMessageSentOverRestIsPushedLiveToo() throws Exception {
        UUID chatId = openChat(buyer);
        BlockingQueue<String> sellerInbox = new LinkedBlockingQueue<>();
        connect(seller, sellerInbox);

        ResponseEntity<String> sent = post(buyer, "/api/chats/" + chatId + "/messages", "{\"text\":\"via rest\"}");

        assertThat(sent.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(next(sellerInbox).get("message").get("text").asText()).isEqualTo("via rest");
    }

    // ---- rules over the socket ----

    @Test
    void aSoldListingClosesTheChatAndOnlyTheSenderIsToldWhy() throws Exception {
        UUID chatId = openChat(buyer);
        BlockingQueue<String> buyerInbox = new LinkedBlockingQueue<>();
        BlockingQueue<String> sellerInbox = new LinkedBlockingQueue<>();
        WebSocketSession buyerSocket = connect(buyer, buyerInbox);
        connect(seller, sellerInbox);
        listingStatus.set(ListingStatus.SOLD);

        buyerSocket.sendMessage(new TextMessage(send(chatId, "c-9", "hello?")));

        JsonNode error = next(buyerInbox);
        assertThat(error.get("type").asText()).isEqualTo("ERROR");
        assertThat(error.get("code").asText()).isEqualTo("CHAT_CLOSED");
        assertThat(error.get("clientMessageId").asText()).isEqualTo("c-9");
        assertThat(sellerInbox.poll(500, TimeUnit.MILLISECONDS)).isNull();
        assertThat(get(buyer, "/api/chats/" + chatId + "/messages")).isEmpty();
        assertThat(get(buyer, "/api/chats/" + chatId).get("canSend").asBoolean()).isFalse();

        listingStatus.set(ListingStatus.ACTIVE);   // relisted: the same chat works again
        buyerSocket.sendMessage(new TextMessage(send(chatId, "c-10", "back again")));
        assertThat(next(buyerInbox).get("message").get("text").asText()).isEqualTo("back again");
    }

    @Test
    void somebodyElsesChatCannotBeWrittenTo() throws Exception {
        UUID chatId = openChat(buyer);
        BlockingQueue<String> strangerInbox = new LinkedBlockingQueue<>();
        BlockingQueue<String> buyerInbox = new LinkedBlockingQueue<>();
        WebSocketSession strangerSocket = connect(stranger, strangerInbox);
        connect(buyer, buyerInbox);

        strangerSocket.sendMessage(new TextMessage(send(chatId, "x-1", "let me in")));

        assertThat(next(strangerInbox).get("code").asText()).isEqualTo("NOT_PARTICIPANT");
        assertThat(buyerInbox.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void badFramesGetErrorsAndTheSocketStaysOpen() throws Exception {
        UUID chatId = openChat(buyer);
        BlockingQueue<String> inbox = new LinkedBlockingQueue<>();
        WebSocketSession socket = connect(buyer, inbox);

        socket.sendMessage(new TextMessage("this is not json"));
        assertThat(next(inbox).get("code").asText()).isEqualTo("INVALID_FRAME");

        socket.sendMessage(new TextMessage("{\"type\":\"DANCE\"}"));
        assertThat(next(inbox).get("code").asText()).isEqualTo("UNKNOWN_FRAME");

        socket.sendMessage(new TextMessage(send(chatId, "c-2", "   ")));
        assertThat(next(inbox).get("code").asText()).isEqualTo("INVALID_MESSAGE");

        assertThat(socket.isOpen()).isTrue();
    }

    // ---- who may connect ----

    @Test
    void aConnectionWithoutAUserIdIsRefused() {
        StandardWebSocketClient client = new StandardWebSocketClient();

        assertThatThrownBy(() -> client.execute(new TextWebSocketHandler() { }, new WebSocketHttpHeaders(),
                URI.create("ws://localhost:" + port + "/ws/chats")).get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasMessageContaining("401");
    }

    // ---- REST around it ----

    @Test
    void openingTheSameChatTwiceGivesTheSameChat() throws Exception {
        UUID first = openChat(buyer);
        UUID second = openChat(buyer);

        assertThat(second).isEqualTo(first);
        JsonNode mine = get(buyer, "/api/chats");
        assertThat(mine.get("items")).hasSize(1);
        assertThat(mine.get("items").get(0).get("otherUser").get("name").asText()).isEqualTo("Asha");
        assertThat(mine.get("items").get(0).get("listing").get("title").asText()).isEqualTo("Physics book");
        assertThat(get(seller, "/api/chats").get("items").get(0).get("otherUser").get("name").asText()).isEqualTo("Ben");
    }

    @Test
    void theOwnerCannotChatOnTheirOwnListing() {
        ResponseEntity<String> response = post(seller, "/api/chats", "{\"listingId\":\"" + listingId + "\"}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).contains("OWN_LISTING");
    }

    @Test
    void aStrangerCannotSeeSomeoneElsesChat() throws Exception {
        UUID chatId = openChat(buyer);

        ResponseEntity<String> response = exchange(stranger, HttpMethod.GET, "/api/chats/" + chatId, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).contains("NOT_PARTICIPANT");
    }

    @Test
    void withoutAUserIdTheRestEndpointsAnswer401() {
        ResponseEntity<String> response = rest.getForEntity("/api/chats", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).contains("UNAUTHENTICATED");
    }

    // ---- helpers ----

    private UUID openChat(UUID user) throws Exception {
        ResponseEntity<String> response = post(user, "/api/chats", "{\"listingId\":\"" + listingId + "\"}");
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return UUID.fromString(mapper.readTree(response.getBody()).get("id").asText());
    }

    private String send(UUID chatId, String clientMessageId, String text) throws Exception {
        return mapper.writeValueAsString(Map.of("type", "SEND", "chatId", chatId.toString(),
                "clientMessageId", clientMessageId, "text", text));
    }

    private WebSocketSession connect(UUID user, BlockingQueue<String> inbox) throws Exception {
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.add("X-User-Id", user.toString());
        return new StandardWebSocketClient().execute(new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession session, TextMessage message) {
                inbox.add(message.getPayload());
            }
        }, headers, URI.create("ws://localhost:" + port + "/ws/chats")).get(5, TimeUnit.SECONDS);
    }

    private JsonNode next(BlockingQueue<String> inbox) throws Exception {
        String frame = inbox.poll(5, TimeUnit.SECONDS);
        assertThat(frame).as("a frame within 5 seconds").isNotNull();
        return mapper.readTree(frame);
    }

    private JsonNode get(UUID user, String path) throws Exception {
        return mapper.readTree(exchange(user, HttpMethod.GET, path, null).getBody());
    }

    private ResponseEntity<String> post(UUID user, String path, String json) {
        return exchange(user, HttpMethod.POST, path, json);
    }

    private ResponseEntity<String> exchange(UUID user, HttpMethod method, String path, String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-User-Id", user.toString());
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.exchange(path, method, new HttpEntity<>(json, headers), String.class);
    }
}
