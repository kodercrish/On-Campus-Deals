package com.oncampusdeals.auth;

import java.time.Duration;

import com.oncampusdeals.auth.config.AuthProperties;

/** Settings shared by the unit tests. */
public final class TestData {

    public static final String TENANT_ID = "11111111-2222-3333-4444-555555555555";
    public static final String CLIENT_ID = "client-123";

    private TestData() {
    }

    public static AuthProperties props() {
        return props("dev", "", "test-state-secret");
    }

    public static AuthProperties props(String provider) {
        return props(provider, "", "test-state-secret");
    }

    public static AuthProperties props(String provider, String privateKeyPem, String stateSecret) {
        return new AuthProperties(
                provider,
                "http://localhost:8080",
                new AuthProperties.Jwt(privateKeyPem, Duration.ofHours(24), "oncampus-deals"),
                new AuthProperties.Cookie("session", true, stateSecret),
                new AuthProperties.Microsoft(TENANT_ID, CLIENT_ID, "secret", "http://localhost:8080/api/auth/callback"));
    }
}
