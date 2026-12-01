package com.oncampusdeals.auth.dto;

/** A finished sign-in: the session JWT to put in the cookie. */
public record LoginResult(String token) {
}
