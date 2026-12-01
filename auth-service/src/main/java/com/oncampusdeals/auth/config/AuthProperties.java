package com.oncampusdeals.auth.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for the auth service (prefix "auth"), filled from application.yml
 * or environment variables / Kubernetes ConfigMap and Secret.
 *
 * @param provider which login provider is active: "microsoft" or "dev"
 * @param appUrl   where the browser is sent after sign-in (the frontend)
 */
@ConfigurationProperties(prefix = "auth")
public record AuthProperties(String provider, String appUrl, Jwt jwt, Cookie cookie, Microsoft microsoft) {

    /** privateKey is a PKCS#8 PEM. If empty, a throwaway key is generated (local dev only). */
    public record Jwt(String privateKey, Duration ttl, String issuer) {
    }

    /** stateSecret signs the login-state cookie. If empty, a random one is used (local dev only). */
    public record Cookie(String name, boolean secure, String stateSecret) {
    }

    /** tenantId must be the tenant's GUID: it is compared with the "tid" claim of the ID token. */
    public record Microsoft(String tenantId, String clientId, String clientSecret, String redirectUri) {
    }
}
