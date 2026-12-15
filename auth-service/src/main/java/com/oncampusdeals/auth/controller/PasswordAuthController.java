package com.oncampusdeals.auth.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.oncampusdeals.auth.dto.PasswordRegistration;
import com.oncampusdeals.auth.dto.PasswordSignIn;
import com.oncampusdeals.auth.dto.SignedIn;
import com.oncampusdeals.auth.dto.UserResponse;
import com.oncampusdeals.auth.security.CookieUtil;
import com.oncampusdeals.auth.service.PasswordAuthService;

/** Email and password sign-in. On success the session cookie is set, the same as after any other sign-in. */
@RestController
@RequestMapping("/api/auth")
public class PasswordAuthController {

    private final PasswordAuthService service;
    private final CookieUtil cookies;

    public PasswordAuthController(PasswordAuthService service, CookieUtil cookies) {
        this.service = service;
        this.cookies = cookies;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@RequestBody PasswordRegistration body) {
        return withSession(HttpStatus.CREATED, service.register(body.name(), body.email(), body.password()));
    }

    @PostMapping("/signin")
    public ResponseEntity<UserResponse> signIn(@RequestBody PasswordSignIn body) {
        return withSession(HttpStatus.OK, service.signIn(body.email(), body.password()));
    }

    private ResponseEntity<UserResponse> withSession(HttpStatus status, SignedIn signedIn) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookies.sessionCookie(signedIn.token()).toString())
                .body(signedIn.user());
    }
}
