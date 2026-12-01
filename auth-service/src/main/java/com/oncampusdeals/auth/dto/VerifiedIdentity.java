package com.oncampusdeals.auth.dto;

/** Who the login provider says the user is. Every provider returns this same shape. */
public record VerifiedIdentity(String provider, String externalId, String email, String name) {
}
