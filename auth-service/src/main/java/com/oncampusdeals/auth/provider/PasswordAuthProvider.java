package com.oncampusdeals.auth.provider;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.VerifiedIdentity;
import com.oncampusdeals.auth.exception.AuthException;

/**
 * Email and password accounts kept in our own database. There is no external page to visit:
 * the login page shows a form and posts it to PasswordAuthController. This class only tells the
 * rest of the service that password sign-in is the active one. AUTH_PROVIDER=password.
 */
@Component
@ConditionalOnProperty(name = "auth.provider", havingValue = PasswordAuthProvider.NAME)
public class PasswordAuthProvider implements AuthProvider {

    public static final String NAME = "password";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String buttonLabel() {
        return "Sign in";
    }

    /** Nothing to redirect to: the form is on our own login page. */
    @Override
    public String buildAuthorizationUrl(LoginState loginState, String loginHint) {
        return "/login";
    }

    @Override
    public VerifiedIdentity handleCallback(String code, LoginState loginState) {
        throw new AuthException("INVALID_CALLBACK");
    }
}
