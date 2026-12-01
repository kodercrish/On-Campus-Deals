package com.oncampusdeals.auth.exception;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.util.UriComponentsBuilder;

import com.oncampusdeals.auth.controller.AuthController;

/** A failed sign-in is a browser redirect, so send the user back to the login page with the reason. */
@RestControllerAdvice(assignableTypes = AuthController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuthExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(AuthExceptionHandler.class);

    private final String appUrl;

    public AuthExceptionHandler(@Value("${auth.app-url}") String appUrl) {
        this.appUrl = appUrl;
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<Void> onAuthException(AuthException e) {
        log.warn("Sign-in failed: {}", e.getCode(), e.getCause());
        URI loginPage = UriComponentsBuilder.fromUriString(appUrl)
                .path("/login")
                .queryParam("error", e.getCode())
                .build().toUri();
        return ResponseEntity.status(HttpStatus.FOUND).location(loginPage).build();
    }
}
