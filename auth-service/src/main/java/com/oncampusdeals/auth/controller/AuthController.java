package com.oncampusdeals.auth.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.oncampusdeals.auth.common.CurrentUser;
import com.oncampusdeals.auth.config.AuthProperties;
import com.oncampusdeals.auth.dto.LoginResult;
import com.oncampusdeals.auth.dto.LoginStart;
import com.oncampusdeals.auth.dto.LoginState;
import com.oncampusdeals.auth.dto.ProviderInfo;
import com.oncampusdeals.auth.dto.UserResponse;
import com.oncampusdeals.auth.exception.AuthException;
import com.oncampusdeals.auth.security.CookieUtil;
import com.oncampusdeals.auth.service.AuthService;
import com.oncampusdeals.auth.service.UserService;

/** The public auth endpoints. HTTP only: read the request, call a service, set cookies, redirect. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final CookieUtil cookies;
    private final AuthProperties props;

    public AuthController(AuthService authService, UserService userService, CookieUtil cookies,
            AuthProperties props) {
        this.authService = authService;
        this.userService = userService;
        this.cookies = cookies;
        this.props = props;
    }

    /** For the login page: which provider is active and what the button says. */
    @GetMapping("/config")
    public ProviderInfo config() {
        return authService.providerInfo();
    }

    /** Starts sign-in: remember the state in a cookie and redirect to the provider. */
    @GetMapping("/login")
    public ResponseEntity<Void> login(@RequestParam(required = false) String hint) {
        LoginStart start = authService.startLogin(hint);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(start.redirectUrl()))
                .header(HttpHeaders.SET_COOKIE, cookies.loginStateCookie(start.loginState()).toString())
                .build();
    }

    /** The provider sends the browser back here. On success set the session cookie and go to the app. */
    @GetMapping("/callback")
    public ResponseEntity<Void> callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            @CookieValue(name = CookieUtil.LOGIN_STATE_COOKIE, required = false) String stateCookie) {
        if (error != null) {
            throw new AuthException("ACCESS_DENIED");
        }
        if (code == null || state == null) {
            throw new AuthException("INVALID_CALLBACK");
        }
        LoginState saved = cookies.readLoginState(stateCookie).orElse(null);
        LoginResult result = authService.completeLogin(code, state, saved);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(props.appUrl()))
                .header(HttpHeaders.SET_COOKIE, cookies.sessionCookie(result.token()).toString())
                .header(HttpHeaders.SET_COOKIE, cookies.clearLoginStateCookie().toString())
                .build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.clearSessionCookie().toString())
                .build();
    }

    /** The signed-in user. The gateway has already checked the JWT and set X-User-Id. */
    @GetMapping("/me")
    public UserResponse me(@CurrentUser UUID userId) {
        return UserResponse.from(userService.getById(userId));
    }
}
