package com.oncampusdeals.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/**
 * Step 2 (order -250): one log line per request when it finishes.
 * Plain key=value for now; switched to JSON in the ELK phase.
 */
@Component
public class AccessLogFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger("access");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long start = System.nanoTime();
        return chain.filter(exchange).doFinally(signal -> {
            HttpStatusCode status = exchange.getResponse().getStatusCode();
            log.info("requestId={} method={} path={} status={} latencyMs={} userId={}",
                    exchange.getAttribute(RequestIdFilter.ATTRIBUTE),
                    exchange.getRequest().getMethod(),
                    exchange.getRequest().getPath().value(),
                    status == null ? "-" : status.value(),
                    (System.nanoTime() - start) / 1_000_000,
                    exchange.getAttributeOrDefault(JwtAuthenticationFilter.USER_ID_ATTRIBUTE, "-"));
        });
    }

    @Override
    public int getOrder() {
        return -250;
    }
}
