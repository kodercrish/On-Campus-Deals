package com.oncampusdeals.chat.messaging;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.stereotype.Component;

/** Finds the handler for a frame's type. */
@Component
public class FrameDispatcher {

    private final Map<String, FrameHandler> handlers = new HashMap<>();

    public FrameDispatcher(List<FrameHandler> all) {
        all.forEach(handler -> handlers.put(handler.type(), handler));
    }

    public void dispatch(UUID userId, ClientFrame frame, Consumer<ServerFrame> reply) {
        FrameHandler handler = frame.type() == null ? null : handlers.get(frame.type());
        if (handler == null) {
            reply.accept(ServerFrame.ErrorFrame.of("UNKNOWN_FRAME", "Unknown frame type", frame.clientMessageId()));
            return;
        }
        handler.handle(userId, frame, reply);
    }
}
