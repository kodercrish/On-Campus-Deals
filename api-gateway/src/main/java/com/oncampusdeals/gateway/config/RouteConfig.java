package com.oncampusdeals.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The routing table (docs/software design/api-gateway/README.md).
 * /internal/** and /.well-known/** are deliberately NOT routed: they are
 * service-to-service only and must not be reachable from outside.
 * The "/** -> web-frontend" route is added when the frontend exists.
 */
@Configuration
public class RouteConfig {

    @Bean
    public RouteLocator routes(RouteLocatorBuilder builder, GatewayProperties props) {
        return builder.routes()
                .route("auth", r -> r.path("/api/auth/**")
                        .uri(props.service("auth")))
                .route("marketplace", r -> r.path("/api/listings/**")   // includes /api/listings/{id}/media
                        .uri(props.service("marketplace")))
                .route("chat", r -> r.path("/api/chats/**")
                        .uri(props.service("chat")))
                // WebSocket: an http:// URI is switched to ws:// automatically for upgrade requests
                .route("chat-ws", r -> r.path("/ws/chats/**")
                        .uri(props.service("chat")))
                .build();
    }
}
