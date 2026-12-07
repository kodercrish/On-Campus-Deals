package com.oncampusdeals.chat.messaging;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Turns a frame into JSON and sends it. A socket that has just closed is not an error. */
@Component
public class FrameSender {

    private static final Logger log = LoggerFactory.getLogger(FrameSender.class);

    private final ObjectMapper mapper;

    public FrameSender(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public void send(WebSocketSession session, ServerFrame frame) {
        try {
            session.sendMessage(new TextMessage(mapper.writeValueAsString(frame)));
        } catch (JsonProcessingException e) {
            log.error("Could not write a frame", e);
        } catch (IOException | IllegalStateException e) {
            log.debug("Could not send to socket {}: {}", session.getId(), e.getMessage());
        }
    }
}
