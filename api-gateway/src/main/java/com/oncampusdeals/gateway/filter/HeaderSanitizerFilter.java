package com.oncampusdeals.gateway.filter;

import java.util.List;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/**
 * Step 3 (order -200): services trust X-User-Id / X-User-Role, so a client
 * must never be able to send them. Remove whatever the client sent; only the
 * JWT filter (step 4) may add them.
 */
@Component
public class HeaderSanitizerFilter implements GlobalFilter, Ordered {

    public static final List<String> STRIPPED = List.of("X-User-Id", "X-User-Role");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerWebExchange clean = exchange.mutate()
                .request(r -> r.headers(h -> STRIPPED.forEach(h::remove)))
                .build();
        return chain.filter(clean);
    }

    @Override
    public int getOrder() {
        return -200;
    }
}
