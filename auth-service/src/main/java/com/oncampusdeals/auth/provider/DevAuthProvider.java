package com.oncampusdeals.auth.provider;

import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.VerifiedIdentity;

/**
 * Fake sign-in for local development, tests and demos: no Microsoft involved.
 * The login hint is the email to sign in as, so two browsers can be two users.
 * Only exists when AUTH_PROVIDER=dev. Never enable it in a shared environment.
 */
@Component
@ConditionalOnProperty(name = "auth.provider", havingValue = "dev")
public class DevAuthProvider implements AuthProvider {

    public static final String NAME = "dev";
    static final String DEFAULT_EMAIL = "student@campus.dev";

    private static final Logger log = LoggerFactory.getLogger(DevAuthProvider.class);

    public DevAuthProvider() {
        log.warn("Dev login is ENABLED: anyone can sign in as any email. Local use only.");
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String buttonLabel() {
        return "Sign in (dev)";
    }

    @Override
    public String buildAuthorizationUrl(LoginState loginState, String loginHint) {
        String email = (loginHint == null || loginHint.isBlank()) ? DEFAULT_EMAIL : loginHint.trim();
        // No external page: go straight back to our own callback with the email as the "code".
        return UriComponentsBuilder.fromPath("/api/auth/callback")
                .queryParam("code", "{code}")
                .queryParam("state", "{state}")
                .encode()                                   // strict: "+" and "@" are escaped too
                .buildAndExpand(Map.of("code", email, "state", loginState.state()))
                .toUriString();
    }

    @Override
    public VerifiedIdentity handleCallback(String code, LoginState loginState) {
        String email = code.toLowerCase(Locale.ROOT);
        String local = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
        String name = local.isEmpty() ? "Dev Student" : Character.toUpperCase(local.charAt(0)) + local.substring(1);
        return new VerifiedIdentity(NAME, email, email, name);
    }
}
