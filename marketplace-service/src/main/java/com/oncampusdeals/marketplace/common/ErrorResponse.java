package com.oncampusdeals.marketplace.common;

/** The one JSON shape every error leaves the platform in (same as the gateway's). */
public record ErrorResponse(int status, String code, String message, String requestId) {
}
