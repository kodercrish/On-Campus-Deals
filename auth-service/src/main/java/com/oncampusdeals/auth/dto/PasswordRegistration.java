package com.oncampusdeals.auth.dto;

/** Body of POST /api/auth/register. Checked in PasswordAuthService, so the messages are the same everywhere. */
public record PasswordRegistration(String name, String email, String password) {
}
