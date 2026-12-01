package com.oncampusdeals.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.oncampusdeals.auth.TestData;
import com.oncampusdeals.auth.dto.LoginResult;
import com.oncampusdeals.auth.dto.LoginStart;
import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.VerifiedIdentity;
import com.oncampusdeals.auth.entity.User;
import com.oncampusdeals.auth.exception.AuthException;
import com.oncampusdeals.auth.provider.AuthProvider;
import com.oncampusdeals.auth.provider.AuthProviderFactory;
import com.oncampusdeals.auth.security.JwtUtil;

class AuthServiceTest {

    private final UserService userService = mock(UserService.class);
    private final JwtUtil jwtUtil = mock(JwtUtil.class);
    private final AuthService authService = new AuthService(
            new AuthProviderFactory(List.of(new FakeProvider()), TestData.props("fake")), userService, jwtUtil);

    @Test
    void startLoginCreatesFreshRandomValuesEachTime() {
        LoginStart first = authService.startLogin(null);
        LoginStart second = authService.startLogin(null);

        assertThat(first.redirectUrl()).isEqualTo("https://idp.test/authorize?state=" + first.loginState().state());
        assertThat(first.loginState().state()).isNotEqualTo(second.loginState().state());
        assertThat(first.loginState().codeVerifier()).hasSizeGreaterThanOrEqualTo(43);   // PKCE minimum
    }

    @Test
    void completeLoginIssuesATokenForTheProvisionedUser() {
        LoginState saved = new LoginState("s1", "n1", "v1");
        User user = new User("Asha", "asha@campus.edu", Instant.now());
        when(userService.provisionOrSync(new VerifiedIdentity("fake", "ext-1", "asha@campus.edu", "Asha")))
                .thenReturn(user);
        when(jwtUtil.issueToken(user)).thenReturn("jwt-for-asha");

        LoginResult result = authService.completeLogin("code-1", "s1", saved);

        assertThat(result.token()).isEqualTo("jwt-for-asha");
    }

    @Test
    void stateThatDoesNotMatchIsRejected() {
        LoginState saved = new LoginState("s1", "n1", "v1");

        assertThatThrownBy(() -> authService.completeLogin("code-1", "other", saved))
                .isInstanceOf(AuthException.class)
                .extracting(e -> ((AuthException) e).getCode()).isEqualTo("STATE_MISMATCH");
    }

    @Test
    void missingSavedStateMeansTheLoginExpired() {
        assertThatThrownBy(() -> authService.completeLogin("code-1", "s1", null))
                .isInstanceOf(AuthException.class)
                .extracting(e -> ((AuthException) e).getCode()).isEqualTo("LOGIN_EXPIRED");
    }

    /** A provider that never leaves the JVM. */
    private static class FakeProvider implements AuthProvider {
        @Override
        public String name() {
            return "fake";
        }

        @Override
        public String buttonLabel() {
            return "Sign in with Fake";
        }

        @Override
        public String buildAuthorizationUrl(LoginState loginState, String loginHint) {
            return "https://idp.test/authorize?state=" + loginState.state();
        }

        @Override
        public VerifiedIdentity handleCallback(String code, LoginState loginState) {
            return new VerifiedIdentity("fake", "ext-1", "asha@campus.edu", "Asha");
        }
    }
}
