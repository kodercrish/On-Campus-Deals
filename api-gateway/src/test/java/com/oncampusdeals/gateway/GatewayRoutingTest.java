package com.oncampusdeals.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Instant;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import com.oncampusdeals.gateway.support.StubServer;
import com.oncampusdeals.gateway.support.TestJwt;

/**
 * The whole gateway, running for real, in front of a stub that stands in for every service
 * (and for auth-service's key endpoint). Checks routing, the JWT check and the headers
 * the services receive.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class GatewayRoutingTest {

    private static final TestJwt AUTH = new TestJwt();
    private static final StubServer SERVICES = startStub();

    private static StubServer startStub() {
        try {
            return new StubServer(AUTH.jwks());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void gatewaySettings(DynamicPropertyRegistry registry) {
        registry.add("gateway.services.auth", SERVICES::baseUrl);
        registry.add("gateway.services.marketplace", SERVICES::baseUrl);
        registry.add("gateway.services.frontend", SERVICES::baseUrl);
        registry.add("gateway.services.chat", GatewayRoutingTest::closedPortUrl);   // a service that is down
        registry.add("gateway.jwks-url", SERVICES::jwksUrl);
    }

    /** An address where nothing is listening. */
    private static String closedPortUrl() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return "http://127.0.0.1:" + socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void stopStub() {
        SERVICES.close();
    }

    @Autowired
    private WebTestClient client;

    @BeforeEach
    void forgetPreviousRequests() {
        SERVICES.reset();
    }

    // ---- public paths ----

    @Test
    void publicPathIsForwardedWithoutAToken() {
        client.get().uri("/api/auth/config").exchange().expectStatus().isOk();

        assertThat(SERVICES.lastPath()).isEqualTo("/api/auth/config");
    }

    @Test
    void identityHeadersSentByTheClientNeverReachAService() {
        client.get().uri("/api/auth/config")
                .header("X-User-Id", "someone-else")
                .header("X-User-Role", "admin")
                .exchange().expectStatus().isOk();

        assertThat(SERVICES.lastHeader("X-User-Id")).isNull();
        assertThat(SERVICES.lastHeader("X-User-Role")).isNull();
    }

    @Test
    void everythingElseGoesToTheFrontend() {
        client.get().uri("/chats/42").exchange().expectStatus().isOk();

        assertThat(SERVICES.lastPath()).isEqualTo("/chats/42");
    }

    // ---- protected paths ----

    @Test
    void protectedPathWithoutACookieIs401AndNeverReachesTheService() {
        client.get().uri("/api/listings").exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().exists("X-Request-Id")
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.code").isEqualTo("UNAUTHENTICATED")
                .jsonPath("$.requestId").isNotEmpty();

        assertThat(SERVICES.calls()).isZero();
    }

    @Test
    void validSessionCookieBecomesUserHeadersForTheService() {
        client.get().uri("/api/listings")
                .cookie("session", AUTH.token("user-7"))
                .exchange().expectStatus().isOk();

        assertThat(SERVICES.lastPath()).isEqualTo("/api/listings");
        assertThat(SERVICES.lastHeader("X-User-Id")).isEqualTo("user-7");
        assertThat(SERVICES.lastHeader("X-User-Role")).isEqualTo("student");
    }

    @Test
    void theUserComesFromTheTokenEvenIfTheClientSendsAnotherId() {
        client.get().uri("/api/listings")
                .cookie("session", AUTH.token("user-7"))
                .header("X-User-Id", "user-8")
                .exchange().expectStatus().isOk();

        assertThat(SERVICES.lastHeader("X-User-Id")).isEqualTo("user-7");
    }

    @Test
    void expiredTokenIs401() {
        String expired = AUTH.token("user-7", "student", Instant.now().minusSeconds(60), TestJwt.ISSUER, AUTH.key());

        client.get().uri("/api/listings").cookie("session", expired).exchange().expectStatus().isUnauthorized();

        assertThat(SERVICES.calls()).isZero();
    }

    @Test
    void forgedTokenIs401() {
        String forged = AUTH.token("admin", "admin", Instant.now().plusSeconds(60), TestJwt.ISSUER, TestJwt.newKey());

        client.get().uri("/api/listings").cookie("session", forged).exchange().expectStatus().isUnauthorized();

        assertThat(SERVICES.calls()).isZero();
    }

    @Test
    void garbageInTheCookieIs401() {
        client.get().uri("/api/chats").cookie("session", "not-a-jwt").exchange().expectStatus().isUnauthorized();
    }

    // ---- never routed ----

    @Test
    void internalAndKeyEndpointsAreNotReachableFromOutside() {
        client.get().uri("/internal/users?ids=1").exchange()
                .expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("NOT_FOUND");
        client.get().uri("/.well-known/jwks.json").exchange().expectStatus().isNotFound();

        assertThat(SERVICES.calls()).isZero();
    }

    @Test
    void unknownApiPathIsAJson404NotTheFrontendPage() {
        client.get().uri("/api/nothing-here")
                .cookie("session", AUTH.token("user-7"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.code").isEqualTo("NOT_FOUND");

        assertThat(SERVICES.calls()).isZero();
    }

    // ---- failures ----

    @Test
    void aServiceThatIsDownIs503WithTheSameJsonShape() {
        client.get().uri("/api/chats")
                .cookie("session", AUTH.token("user-7"))
                .exchange()
                .expectStatus().isEqualTo(503)
                .expectBody()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.requestId").isNotEmpty();
    }

    // ---- request ids ----

    @Test
    void everyRequestGetsAnIdThatTheServiceAlsoSees() {
        String responseId = client.get().uri("/api/auth/config").exchange()
                .expectHeader().exists("X-Request-Id")
                .returnResult(String.class).getResponseHeaders().getFirst("X-Request-Id");

        assertThat(responseId).isNotBlank();
        assertThat(SERVICES.lastHeader("X-Request-Id")).isEqualTo(responseId);
    }

    @Test
    void aReasonableIncomingRequestIdIsKept() {
        client.get().uri("/api/auth/config").header("X-Request-Id", "trace-123").exchange()
                .expectHeader().valueEquals("X-Request-Id", "trace-123");

        assertThat(SERVICES.lastHeader("X-Request-Id")).isEqualTo("trace-123");
    }
}
