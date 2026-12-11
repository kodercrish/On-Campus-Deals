package com.oncampusdeals.gateway.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

class HeaderSanitizerFilterTest {

    @Test
    void removesIdentityHeadersSentByTheClient() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/listings")
                        .header("X-User-Id", "someone-else")
                        .header("X-User-Role", "admin")
                        .header("Accept", "application/json"));

        AtomicReference<ServerWebExchange> passedOn = new AtomicReference<>();
        GatewayFilterChain chain = e -> {
            passedOn.set(e);
            return Mono.empty();
        };

        new HeaderSanitizerFilter().filter(exchange, chain).block();

        var headers = passedOn.get().getRequest().getHeaders();
        assertThat(headers.containsKey("X-User-Id")).isFalse();
        assertThat(headers.containsKey("X-User-Role")).isFalse();
        assertThat(headers.getFirst("Accept")).isEqualTo("application/json");
    }
}
