package com.oncampusdeals.chat.messaging;

import java.util.UUID;
import java.util.function.Consumer;

/** Handles one type of frame. A new frame type is one new handler, with no new if/else. */
public interface FrameHandler {

    /** The frame "type" this handler is for. */
    String type();

    /** @param reply sends a frame back to the socket this frame came from */
    void handle(UUID userId, ClientFrame frame, Consumer<ServerFrame> reply);
}
