package com.oncampusdeals.auth.dto;

/** A finished password sign-in: who it is, and the session JWT for the cookie. */
public record SignedIn(UserResponse user, String token) {
}
