package com.oncampusdeals.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.oncampusdeals.gateway.config.GatewayProperties;

class RouteSecurityPolicyTest {

    private final RouteSecurityPolicy policy = new RouteSecurityPolicy(new GatewayProperties(
            Map.of(), URI.create("http://auth/jwks"), "oncampus-deals", "session",
            List.of("/api/auth/config", "/api/auth/login", "/api/auth/callback", "/api/auth/logout")));

    @Test
    void listedPublicPathsNeedNoToken() {
        assertThat(policy.requiresJwt("/api/auth/login")).isFalse();
        assertThat(policy.requiresJwt("/api/auth/callback")).isFalse();
        assertThat(policy.requiresJwt("/api/auth/config")).isFalse();
        assertThat(policy.requiresJwt("/api/auth/logout")).isFalse();
    }

    @Test
    void everyOtherApiPathNeedsAToken() {
        assertThat(policy.requiresJwt("/api/auth/me")).isTrue();
        assertThat(policy.requiresJwt("/api/listings")).isTrue();
        assertThat(policy.requiresJwt("/api/listings/123/media")).isTrue();
        assertThat(policy.requiresJwt("/api/chats")).isTrue();
        assertThat(policy.requiresJwt("/api/brand-new-endpoint")).isTrue();   // forgotten = protected
    }

    @Test
    void webSocketPathsNeedAToken() {
        assertThat(policy.requiresJwt("/ws/chats")).isTrue();
    }

    @Test
    void lookAlikesOfPublicPathsAreStillProtected() {
        assertThat(policy.requiresJwt("/api/auth/login/extra")).isTrue();
        assertThat(policy.requiresJwt("/api/auth/login/../me")).isTrue();
        assertThat(policy.requiresJwt("/api/auth/loginx")).isTrue();
    }

    @Test
    void frontendFilesNeedNoToken() {
        assertThat(policy.requiresJwt("/")).isFalse();
        assertThat(policy.requiresJwt("/login")).isFalse();
        assertThat(policy.requiresJwt("/assets/app.js")).isFalse();
        assertThat(policy.requiresJwt("/chats/42")).isFalse();
    }
}
