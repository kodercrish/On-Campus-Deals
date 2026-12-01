package com.oncampusdeals.gateway.security;

import java.util.Optional;

import org.springframework.http.HttpCookie;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;

import com.oncampusdeals.gateway.config.GatewayProperties;

@Component
public class CookieTokenResolver implements TokenResolver {

    private final String cookieName;

    public CookieTokenResolver(GatewayProperties props) {
        this.cookieName = props.cookieName();
    }

    @Override
    public Optional<String> resolve(ServerHttpRequest request) {
        HttpCookie cookie = request.getCookies().getFirst(cookieName);
        return Optional.ofNullable(cookie)
                .map(HttpCookie::getValue)
                .filter(value -> !value.isBlank());
    }
}
