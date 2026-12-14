package com.oncampusdeals.chat.common;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Addresses of the other services this one calls (prefix "services"). */
@ConfigurationProperties(prefix = "services")
public record ServiceProperties(URI authUrl, URI marketplaceUrl) {
}
