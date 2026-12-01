package com.oncampusdeals.auth.dto;

/** What the login page needs: the active provider and the text for its button. */
public record ProviderInfo(String provider, String buttonLabel) {
}
