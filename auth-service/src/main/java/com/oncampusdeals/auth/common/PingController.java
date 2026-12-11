package com.oncampusdeals.auth.common;

import java.time.Instant;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Walking-skeleton endpoint: proves that a request can travel
 * browser/curl -> gateway -> this service. Remove once real endpoints exist.
 */
@RestController
public class PingController {

    @GetMapping("/api/auth/ping")
    public Map<String, Object> ping() {
        return Map.of(
                "service", "auth-service",
                "status", "ok",
                "time", Instant.now().toString());
    }
}
