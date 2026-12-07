package com.oncampusdeals.chat.messaging;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler handler;

    public WebSocketConfig(ChatWebSocketHandler handler) {
        this.handler = handler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws/chats")
                .addInterceptors(new UserHandshakeInterceptor())
                // Browsers connect through the gateway, which has already checked who they are and
                // rewrites the Host header, so the usual same-origin check would reject every one.
                .setAllowedOriginPatterns("*");
    }
}
