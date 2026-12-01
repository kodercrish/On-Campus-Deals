package com.oncampusdeals.auth.service;

import java.security.SecureRandom;
import java.util.Base64;

import org.springframework.stereotype.Service;

import com.oncampusdeals.auth.dto.LoginResult;
import com.oncampusdeals.auth.dto.LoginStart;
import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.ProviderInfo;
import com.oncampusdeals.auth.dto.VerifiedIdentity;
import com.oncampusdeals.auth.entity.User;
import com.oncampusdeals.auth.exception.AuthException;
import com.oncampusdeals.auth.provider.AuthProvider;
import com.oncampusdeals.auth.provider.AuthProviderFactory;
import com.oncampusdeals.auth.security.JwtUtil;

/** The sign-in flow in two calls, hiding the provider, user and JWT steps from the controller. */
@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthProvider provider;
    private final UserService userService;
    private final JwtUtil jwtUtil;

    public AuthService(AuthProviderFactory factory, UserService userService, JwtUtil jwtUtil) {
        this.provider = factory.active();
        this.userService = userService;
        this.jwtUtil = jwtUtil;
    }

    public ProviderInfo providerInfo() {
        return new ProviderInfo(provider.name(), provider.buttonLabel());
    }

    public LoginStart startLogin(String loginHint) {
        LoginState loginState = new LoginState(randomToken(), randomToken(), randomToken());
        return new LoginStart(provider.buildAuthorizationUrl(loginState, loginHint), loginState);
    }

    /**
     * @param savedState what startLogin remembered in the cookie (null if the cookie is missing or invalid)
     */
    public LoginResult completeLogin(String code, String returnedState, LoginState savedState) {
        if (savedState == null) {
            throw new AuthException("LOGIN_EXPIRED");
        }
        if (!savedState.state().equals(returnedState)) {
            throw new AuthException("STATE_MISMATCH");
        }
        VerifiedIdentity identity = provider.handleCallback(code, savedState);
        User user = userService.provisionOrSync(identity);
        return new LoginResult(jwtUtil.issueToken(user));
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
