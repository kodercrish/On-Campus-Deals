package com.oncampusdeals.marketplace.common;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Addresses of the other services this one calls (prefix "services").
 *
 * @param mlUrl the ML service; empty means it is not used, and listings work without its advice
 */
@ConfigurationProperties(prefix = "services")
public record ServiceProperties(URI authUrl, URI mlUrl) {

    public boolean mlEnabled() {
        return mlUrl != null && !mlUrl.toString().isBlank();
    }
}
