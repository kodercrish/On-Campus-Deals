package com.oncampusdeals.gateway.filter;

import java.util.List;
import java.util.Optional;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import com.oncampusdeals.gateway.error.ErrorResponseWriter;
import com.oncampusdeals.gateway.security.RouteSecurityPolicy;
import com.oncampusdeals.gateway.security.TokenResolver;
import com.oncampusdeals.gateway.security.TokenUnavailableException;
import com.oncampusdeals.gateway.security.TokenVerifier;
import com.oncampusdeals.gateway.security.VerifiedToken;

import reactor.core.publisher.Mono;

/**
 * Step 4 (order -100): protected paths need a valid session JWT. A valid token becomes the
 * X-User-Id and X-User-Role headers that the services trust; anything else gets 401.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    public static final String USER_ID_ATTRIBUTE = "userId";
    private static final String DEFAULT_ROLE = "student";

    private final RouteSecurityPolicy policy;
    private final List<TokenResolver> resolvers;
    private final TokenVerifier verifier;
    private final ErrorResponseWriter errors;

    public JwtAuthenticationFilter(RouteSecurityPolicy policy, List<TokenResolver> resolvers,
            TokenVerifier verifier, ErrorResponseWriter errors) {
        this.policy = policy;
        this.resolvers = resolvers;
        this.verifier = verifier;
        this.errors = errors;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!policy.requiresJwt(exchange.getRequest().getPath().value())) {
            return chain.filter(exchange);
        }
        Optional<String> token = resolvers.stream()
                .map(resolver -> resolver.resolve(exchange.getRequest()))
                .flatMap(Optional::stream)
                .findFirst();
        if (token.isEmpty()) {
            return unauthenticated(exchange);
        }
        return verifier.verify(token.get())
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(verified -> verified
                        .map(valid -> chain.filter(withIdentity(exchange, valid)))
                        .orElseGet(() -> unauthenticated(exchange)))
                .onErrorResume(TokenUnavailableException.class, e -> errors.write(exchange,
                        HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "Cannot check your session right now"));
    }

    private ServerWebExchange withIdentity(ServerWebExchange exchange, VerifiedToken token) {
        exchange.getAttributes().put(USER_ID_ATTRIBUTE, token.userId());
        String role = token.role() == null ? DEFAULT_ROLE : token.role();
        return exchange.mutate()
                .request(r -> r.headers(h -> {
                    h.set("X-User-Id", token.userId());
                    h.set("X-User-Role", role);
                }))
                .build();
    }

    private Mono<Void> unauthenticated(ServerWebExchange exchange) {
        return errors.write(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Please sign in");
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
