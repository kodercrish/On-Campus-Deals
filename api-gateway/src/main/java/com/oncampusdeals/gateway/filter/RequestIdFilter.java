package com.oncampusdeals.gateway.filter;

import java.util.UUID;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/**
 * Step 1 (order -300): give every request an id, so one request can be
 * followed across gateway and service logs (later in ELK).
 * Reuses a sane incoming X-Request-Id, otherwise creates a UUID.
 */
@Component
public class RequestIdFilter implements GlobalFilter, Ordered {

    public static final String HEADER = "X-Request-Id";
    public static final String ATTRIBUTE = "requestId";
    private static final int MAX_LENGTH = 100;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String incoming = exchange.getRequest().getHeaders().getFirst(HEADER);
        String requestId = (incoming != null && !incoming.isBlank() && incoming.length() <= MAX_LENGTH)
                ? incoming
                : UUID.randomUUID().toString();

        ServerWebExchange withId = exchange.mutate()
                .request(r -> r.headers(h -> h.set(HEADER, requestId)))
                .build();
        withId.getAttributes().put(ATTRIBUTE, requestId);
        withId.getResponse().getHeaders().set(HEADER, requestId);
        return chain.filter(withId);
    }

    @Override
    public int getOrder() {
        return -300;
    }
}
