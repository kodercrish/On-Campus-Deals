package com.oncampusdeals.gateway.security;

/** What the gateway learns from a valid session token. */
public record VerifiedToken(String userId, String role) {
}
