package com.oncampusdeals.gateway.error;

/** The one JSON shape every error leaves the platform in (the services use the same one). */
public record ErrorResponse(int status, String code, String message, String requestId) {
}
