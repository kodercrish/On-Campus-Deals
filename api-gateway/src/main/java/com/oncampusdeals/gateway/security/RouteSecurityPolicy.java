package com.oncampusdeals.gateway.security;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import com.oncampusdeals.gateway.config.GatewayProperties;

/**
 * Decides which paths need a JWT. Fail-closed: everything under /api and /ws needs one
 * unless it is explicitly listed as public, so a forgotten new endpoint is protected.
 */
@Component
public class RouteSecurityPolicy {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private final List<String> publicPaths;

    public RouteSecurityPolicy(GatewayProperties props) {
        this.publicPaths = props.publicPaths() == null ? List.of() : List.copyOf(props.publicPaths());
    }

    public boolean requiresJwt(String path) {
        boolean apiArea = path.startsWith("/api/") || path.startsWith("/ws/");
        return apiArea && publicPaths.stream().noneMatch(pattern -> MATCHER.match(pattern, path));
    }
}
