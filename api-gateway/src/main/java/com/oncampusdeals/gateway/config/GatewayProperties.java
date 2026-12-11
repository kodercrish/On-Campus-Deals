package com.oncampusdeals.gateway.config;

import java.net.URI;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Externalized configuration (prefix "gateway"), filled from application.yml
 * or environment variables / Kubernetes ConfigMap.
 *
 * @param services   base URL of each downstream service: auth, marketplace, chat
 * @param devUserId  SKELETON ONLY: if set, the stub JWT filter forwards this user id.
 *                   Leave empty in any shared environment.
 */
@ConfigurationProperties(prefix = "gateway")
public record GatewayProperties(Map<String, URI> services, String devUserId) {

    public URI service(String name) {
        URI uri = services == null ? null : services.get(name);
        if (uri == null) {
            throw new IllegalStateException("Missing config: gateway.services." + name);
        }
        return uri;
    }
}
