package com.oncampusdeals.chat.messaging;

import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/**
 * The gateway has already checked the JWT on the handshake and added X-User-Id. Keep that id on
 * the socket, so every frame that follows is known to come from that user.
 */
public class UserHandshakeInterceptor implements HandshakeInterceptor {

    public static final String USER_ID = "userId";

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
            Map<String, Object> attributes) {
        String header = request.getHeaders().getFirst("X-User-Id");
        try {
            if (header != null) {
                attributes.put(USER_ID, UUID.fromString(header));
                return true;
            }
        } catch (IllegalArgumentException e) {
            // falls through: not a valid user id
        }
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        return false;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
            Exception exception) {
        // nothing to do
    }
}
