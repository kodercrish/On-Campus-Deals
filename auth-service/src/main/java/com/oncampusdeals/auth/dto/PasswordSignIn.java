package com.oncampusdeals.auth.dto;

/** Body of POST /api/auth/signin. */
public record PasswordSignIn(String email, String password) {
}
