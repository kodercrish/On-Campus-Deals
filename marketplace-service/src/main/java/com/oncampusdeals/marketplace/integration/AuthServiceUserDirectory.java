package com.oncampusdeals.marketplace.integration;

import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.oncampusdeals.marketplace.common.ServiceProperties;

/** Asks auth-service for names, one batch call per page. If it cannot answer, the page still loads. */
@Component
public class AuthServiceUserDirectory implements UserDirectory {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceUserDirectory.class);

    private final RestClient http;

    public AuthServiceUserDirectory(ServiceProperties services) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(2000);
        this.http = RestClient.builder()
                .baseUrl(services.authUrl().toString())
                .requestFactory(factory)
                .build();
    }

    @Override
    public Map<UUID, String> namesOf(Collection<UUID> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        String ids = userIds.stream().distinct().map(UUID::toString).collect(Collectors.joining(","));
        try {
            UserName[] users = http.get()
                    .uri(uri -> uri.path("/internal/users").queryParam("ids", ids).build())
                    .retrieve()
                    .body(UserName[].class);
            return users == null ? Map.of()
                    : Arrays.stream(users).collect(Collectors.toMap(UserName::userId, UserName::name));
        } catch (RestClientException e) {
            log.warn("Could not load user names from auth-service: {}", e.getMessage());
            return Map.of();
        }
    }

    /** One entry of auth-service's /internal/users answer. */
    record UserName(UUID userId, String name) {
    }
}
