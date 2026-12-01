package com.oncampusdeals.auth.dto;

/** Random values created when sign-in starts and checked when it comes back. */
public record LoginState(String state, String nonce, String codeVerifier) {
}
