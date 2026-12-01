package com.oncampusdeals.gateway.config;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Externalized configuration (prefix "gateway"), filled from application.yml
 * or environment variables / Kubernetes ConfigMap.
 *
 * @param services    base URL of each downstream: auth, marketplace, chat, frontend
 * @param jwksUrl     where auth-service publishes its public key
 * @param jwtIssuer   the "iss" every session token must carry
 * @param cookieName  name of the session cookie that holds the JWT
 * @param publicPaths paths under /api and /ws that need no JWT (everything else there does)
 */
@ConfigurationProperties(prefix = "gateway")
public record GatewayProperties(
        Map<String, URI> services,
        URI jwksUrl,
        String jwtIssuer,
        String cookieName,
        List<String> publicPaths) {

    public URI service(String name) {
        URI uri = services == null ? null : services.get(name);
        if (uri == null) {
            throw new IllegalStateException("Missing config: gateway.services." + name);
        }
        return uri;
    }
}
