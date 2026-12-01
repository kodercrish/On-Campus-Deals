package com.oncampusdeals.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import reactor.core.publisher.Mono;

/**
 * The routing table (docs/software design/api-gateway/README.md). Order matters: the first
 * matching route wins, so the catch-all frontend route comes last.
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
                // Never forwarded: /internal and /.well-known are for service-to-service calls only,
                // and an unknown /api path should be a JSON 404, not the frontend page.
                .route("not-routed", r -> r.path("/internal/**", "/.well-known/**", "/api/**", "/ws/**")
                        .filters(f -> f.filter((exchange, chain) ->
                                Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND))))
                        .uri("no://op"))
                .route("frontend", r -> r.path("/**")
                        .uri(props.service("frontend")))
                .build();
    }
}
