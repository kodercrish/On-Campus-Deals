package com.oncampusdeals.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

import com.oncampusdeals.auth.TestData;
import com.oncampusdeals.auth.dto.LoginState;

class CookieUtilTest {

    private final Clock now = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC);
    private final CookieUtil cookies = new CookieUtil(TestData.props(), now);
    private final LoginState state = new LoginState("state-1", "nonce-1", "verifier-1");

    @Test
    void sessionCookieIsHttpOnlySecureAndLastsAsLongAsTheJwt() {
        ResponseCookie cookie = cookies.sessionCookie("the.jwt.token");

        assertThat(cookie.getName()).isEqualTo("session");
        assertThat(cookie.getValue()).isEqualTo("the.jwt.token");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Lax");
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.getMaxAge()).isEqualTo(Duration.ofHours(24));
    }

    @Test
    void clearingTheSessionCookieExpiresItAtOnce() {
        assertThat(cookies.clearSessionCookie().getMaxAge()).isEqualTo(Duration.ZERO);
    }

    @Test
    void loginStateSurvivesTheRoundTrip() {
        ResponseCookie cookie = cookies.loginStateCookie(state);

        assertThat(cookie.getPath()).isEqualTo("/api/auth");
        assertThat(cookies.readLoginState(cookie.getValue())).contains(state);
    }

    @Test
    void tamperedLoginStateIsRejected() {
        String value = cookies.loginStateCookie(state).getValue();
        String forged = "A" + value.substring(1);

        assertThat(cookies.readLoginState(forged)).isEmpty();
    }

    @Test
    void loginStateSignedWithAnotherSecretIsRejected() {
        CookieUtil other = new CookieUtil(TestData.props("dev", "", "another-secret"), now);

        assertThat(cookies.readLoginState(other.loginStateCookie(state).getValue())).isEmpty();
    }

    @Test
    void loginStateExpiresAfterTenMinutes() {
        String value = cookies.loginStateCookie(state).getValue();
        CookieUtil later = new CookieUtil(TestData.props(), Clock.offset(now, Duration.ofMinutes(11)));

        assertThat(later.readLoginState(value)).isEmpty();
    }

    @Test
    void missingOrGarbageLoginStateIsRejected() {
        assertThat(cookies.readLoginState(null)).isEmpty();
        assertThat(cookies.readLoginState("not-a-cookie")).isEmpty();
        assertThat(cookies.readLoginState("a.b.c")).isEmpty();
    }
}
