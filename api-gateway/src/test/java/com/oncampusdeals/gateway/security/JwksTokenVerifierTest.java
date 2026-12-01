package com.oncampusdeals.gateway.security;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.oncampusdeals.gateway.config.GatewayProperties;
import com.oncampusdeals.gateway.support.StubServer;
import com.oncampusdeals.gateway.support.TestJwt;

import reactor.test.StepVerifier;

class JwksTokenVerifierTest {

    private static final TestJwt AUTH = new TestJwt();
    private static StubServer authService;
    private static JwksTokenVerifier verifier;

    @BeforeAll
    static void start() throws Exception {
        authService = new StubServer(AUTH.jwks());
        verifier = new JwksTokenVerifier(properties(authService.jwksUrl()));
    }

    @AfterAll
    static void stop() {
        authService.close();
    }

    @Test
    void validTokenGivesTheUserAndRole() {
        StepVerifier.create(verifier.verify(AUTH.token("user-1")))
                .expectNext(new VerifiedToken("user-1", "student"))
                .verifyComplete();
    }

    @Test
    void expiredTokenIsRejected() {
        String expired = AUTH.token("user-1", "student", Instant.now().minusSeconds(3600), TestJwt.ISSUER, AUTH.key());

        StepVerifier.create(verifier.verify(expired)).verifyComplete();
    }

    @Test
    void tokenFromAnotherIssuerIsRejected() {
        String token = AUTH.token("user-1", "student", Instant.now().plusSeconds(60), "someone-else", AUTH.key());

        StepVerifier.create(verifier.verify(token)).verifyComplete();
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        String forged = AUTH.token("admin", "admin", Instant.now().plusSeconds(60), TestJwt.ISSUER, TestJwt.newKey());

        StepVerifier.create(verifier.verify(forged)).verifyComplete();
    }

    @Test
    void garbageIsRejected() {
        StepVerifier.create(verifier.verify("not-a-jwt")).verifyComplete();
        StepVerifier.create(verifier.verify("a.b.c")).verifyComplete();
    }

    @Test
    void unreachableAuthServiceIsReportedAsUnavailableNotAsABadToken() {
        JwksTokenVerifier offline = new JwksTokenVerifier(properties("http://127.0.0.1:1/.well-known/jwks.json"));

        StepVerifier.create(offline.verify(AUTH.token("user-1")))
                .expectError(TokenUnavailableException.class)
                .verify(Duration.ofSeconds(10));
    }

    private static GatewayProperties properties(String jwksUrl) {
        return new GatewayProperties(Map.of(), URI.create(jwksUrl), TestJwt.ISSUER, "session", List.of());
    }
}
