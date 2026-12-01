package com.oncampusdeals.gateway.security;

import java.util.Optional;

import org.springframework.http.server.reactive.ServerHttpRequest;

/**
 * Finds the JWT in a request. v1 reads the session cookie; a mobile app that sends
 * "Authorization: Bearer" would just add another implementation.
 */
public interface TokenResolver {

    Optional<String> resolve(ServerHttpRequest request);
}
