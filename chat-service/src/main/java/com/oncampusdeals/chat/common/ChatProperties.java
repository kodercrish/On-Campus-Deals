package com.oncampusdeals.chat.common;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Chat settings (prefix "chat").
 *
 * @param broker          "redis" (several replicas) or "local" (one replica, no Redis needed)
 * @param listingCacheTtl how long a listing's status is remembered before marketplace is asked again
 */
@ConfigurationProperties(prefix = "chat")
public record ChatProperties(String broker, Duration listingCacheTtl) {
}
