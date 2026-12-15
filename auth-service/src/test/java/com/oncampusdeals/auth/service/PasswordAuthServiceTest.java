package com.oncampusdeals.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import com.oncampusdeals.auth.TestData;
import com.oncampusdeals.auth.common.ApiException;
import com.oncampusdeals.auth.dto.SignedIn;
import com.oncampusdeals.auth.entity.User;
import com.oncampusdeals.auth.provider.AuthProviderFactory;
import com.oncampusdeals.auth.provider.DevAuthProvider;
import com.oncampusdeals.auth.provider.PasswordAuthProvider;
import com.oncampusdeals.auth.repository.UserRepository;
import com.oncampusdeals.auth.security.JwtUtil;

class PasswordAuthServiceTest {

    private static final String PASSWORD = "correct horse";

    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC);
    private final UserRepository users = mock(UserRepository.class);
    private final JwtUtil jwtUtil = new JwtUtil(TestData.props(), clock);

    private PasswordAuthService service(String allowedDomains) {
        AuthProviderFactory providers = new AuthProviderFactory(List.of(new PasswordAuthProvider()), TestData.props("password"));
        return new PasswordAuthService(users, jwtUtil, clock, providers, allowedDomains);
    }

    private PasswordAuthService service() {
        return service("");
    }

    private ApiException failure(Runnable call) {
        return (ApiException) org.junit.jupiter.api.Assertions.assertThrows(ApiException.class, call::run);
    }

    @Test
    void registeringCreatesTheAccountWithAHashedPasswordAndSignsIn() {
        when(users.findByEmail("asha@campus.edu")).thenReturn(Optional.empty());

        SignedIn result = service().register("  Asha Rao ", " Asha@Campus.edu ", PASSWORD);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("Asha Rao");
        assertThat(saved.getValue().getEmail()).isEqualTo("asha@campus.edu");
        assertThat(saved.getValue().getPasswordHash()).startsWith("$2").doesNotContain(PASSWORD);
        assertThat(result.user().email()).isEqualTo("asha@campus.edu");
        assertThat(result.token()).isNotBlank();
    }

    @Test
    void anEmailCanOnlyBeUsedOnce() {
        when(users.findByEmail("asha@campus.edu")).thenReturn(Optional.of(new User("Asha", "asha@campus.edu", clock.instant())));

        ApiException e = failure(() -> service().register("Asha", "asha@campus.edu", PASSWORD));

        assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(e.getCode()).isEqualTo("EMAIL_TAKEN");
        verify(users, never()).save(any());
    }

    @Test
    void badInputIsRefusedWithAReason() {
        assertThat(failure(() -> service().register("", "a@b.co", PASSWORD)).getCode()).isEqualTo("NAME_INVALID");
        assertThat(failure(() -> service().register("Asha", "not-an-email", PASSWORD)).getCode()).isEqualTo("EMAIL_INVALID");
        assertThat(failure(() -> service().register("Asha", "a@b.co", "short")).getCode()).isEqualTo("PASSWORD_INVALID");
        assertThat(failure(() -> service().register("Asha", "a@b.co", "x".repeat(73))).getCode()).isEqualTo("PASSWORD_INVALID");
        verify(users, never()).save(any());
    }

    @Test
    void registrationCanBeLimitedToCampusEmails() {
        when(users.findByEmail(any())).thenReturn(Optional.empty());

        ApiException e = failure(() -> service("iiitb.ac.in").register("Asha", "asha@gmail.com", PASSWORD));

        assertThat(e.getCode()).isEqualTo("EMAIL_NOT_ALLOWED");
        assertThat(service("iiitb.ac.in, campus.edu").register("Asha", "asha@campus.edu", PASSWORD).token()).isNotBlank();
    }

    @Test
    void theRightPasswordSignsIn() {
        when(users.findByEmail("asha@campus.edu")).thenReturn(Optional.empty());
        service().register("Asha", "asha@campus.edu", PASSWORD);
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        when(users.findByEmail("asha@campus.edu")).thenReturn(Optional.of(saved.getValue()));

        SignedIn result = service().signIn("ASHA@campus.edu ", PASSWORD);

        assertThat(result.user().name()).isEqualTo("Asha");
    }

    @Test
    void aWrongPasswordAndAnUnknownEmailGetTheSameAnswer() {
        User asha = new User("Asha", "asha@campus.edu", clock.instant());
        asha.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(PASSWORD));
        when(users.findByEmail("asha@campus.edu")).thenReturn(Optional.of(asha));
        when(users.findByEmail("nobody@campus.edu")).thenReturn(Optional.empty());

        ApiException wrong = failure(() -> service().signIn("asha@campus.edu", "wrong password"));
        ApiException unknown = failure(() -> service().signIn("nobody@campus.edu", PASSWORD));

        assertThat(wrong.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(wrong.getCode()).isEqualTo(unknown.getCode()).isEqualTo("BAD_CREDENTIALS");
        assertThat(wrong.getMessage()).isEqualTo(unknown.getMessage());
    }

    @Test
    void anAccountWithoutAPasswordCannotSignInWithOne() {
        when(users.findByEmail("asha@campus.edu")).thenReturn(Optional.of(new User("Asha", "asha@campus.edu", clock.instant())));

        assertThat(failure(() -> service().signIn("asha@campus.edu", PASSWORD)).getCode()).isEqualTo("BAD_CREDENTIALS");
    }

    @Test
    void whenAnotherProviderIsActiveThePasswordEndpointsAreOff() {
        AuthProviderFactory devOnly = new AuthProviderFactory(List.of(new DevAuthProvider()), TestData.props("dev"));
        PasswordAuthService off = new PasswordAuthService(users, jwtUtil, clock, devOnly, "");

        assertThatThrownBy(() -> off.signIn("asha@campus.edu", PASSWORD))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("NOT_ENABLED"));
    }
}
