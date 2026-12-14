package com.oncampusdeals.chat.messaging;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** One socket per browser tab at /ws/chats. All of a user's chats share it. */
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final String SAFE_SESSION = "safeSession";
    private static final int SEND_TIME_LIMIT_MS = 5_000;
    private static final int BUFFER_LIMIT_BYTES = 512 * 1024;

    private final SessionRegistry registry;
    private final FrameDispatcher dispatcher;
    private final FrameSender sender;
    private final ObjectMapper mapper;

    public ChatWebSocketHandler(SessionRegistry registry, FrameDispatcher dispatcher, FrameSender sender,
            ObjectMapper mapper) {
        this.registry = registry;
        this.dispatcher = dispatcher;
        this.sender = sender;
        this.mapper = mapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        // Several threads may send to one socket (replies and pushed messages); this makes that safe.
        WebSocketSession safe = new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MS, BUFFER_LIMIT_BYTES);
        session.getAttributes().put(SAFE_SESSION, safe);
        registry.add(userOf(session), safe);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        WebSocketSession safe = safeOf(session);
        ClientFrame frame;
        try {
            frame = mapper.readValue(message.getPayload(), ClientFrame.class);
        } catch (JsonProcessingException e) {
            sender.send(safe, ServerFrame.ErrorFrame.of("INVALID_FRAME", "The frame is not valid JSON", null));
            return;
        }
        dispatcher.dispatch(userOf(session), frame, reply -> sender.send(safe, reply));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.remove(userOf(session), safeOf(session));
    }

    private static UUID userOf(WebSocketSession session) {
        return (UUID) session.getAttributes().get(UserHandshakeInterceptor.USER_ID);
    }

    private static WebSocketSession safeOf(WebSocketSession session) {
        return (WebSocketSession) session.getAttributes().get(SAFE_SESSION);
    }
}
