package com.oncampusdeals.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import com.oncampusdeals.gateway.config.GatewayProperties;

import reactor.core.publisher.Mono;

/**
 * Step 4 (order -100). SKELETON STUB: lets every request through.
 *
 * TODO (features phase): read the JWT from the session cookie (TokenResolver),
 * verify it against auth-service's JWKS (TokenVerifier), answer 401 for
 * protected paths (RouteSecurityPolicy, fail-closed), and set X-User-Id / X-User-Role
 * from the token.
 *
 * Until then, if gateway.dev-user-id is set, that id is forwarded so the
 * services can be tried with a fake user.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    public static final String USER_ID_ATTRIBUTE = "userId";

    private final GatewayProperties props;

    public JwtAuthenticationFilter(GatewayProperties props) {
        this.props = props;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String devUserId = props.devUserId();
        if (devUserId == null || devUserId.isBlank()) {
            return chain.filter(exchange);
        }
        exchange.getAttributes().put(USER_ID_ATTRIBUTE, devUserId);
        ServerWebExchange withUser = exchange.mutate()
                .request(r -> r.headers(h -> {
                    h.set("X-User-Id", devUserId);
                    h.set("X-User-Role", "student");
                }))
                .build();
        return chain.filter(withUser);
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
