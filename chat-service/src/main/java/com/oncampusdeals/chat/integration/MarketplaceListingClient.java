package com.oncampusdeals.chat.integration;

import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.oncampusdeals.chat.common.ApiException;
import com.oncampusdeals.chat.common.ServiceProperties;

/** Asks marketplace-service about listings, one batch call at a time. */
@Component
public class MarketplaceListingClient implements ListingDirectory {

    private final RestClient http;

    public MarketplaceListingClient(ServiceProperties services) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(3000);
        this.http = RestClient.builder()
                .baseUrl(services.marketplaceUrl().toString())
                .requestFactory(factory)
                .build();
    }

    @Override
    public Map<UUID, ListingInfo> findAll(Collection<UUID> listingIds) {
        if (listingIds.isEmpty()) {
            return Map.of();
        }
        String ids = listingIds.stream().distinct().map(UUID::toString).collect(Collectors.joining(","));
        try {
            ListingInfo[] found = http.get()
                    .uri(uri -> uri.path("/internal/listings").queryParam("ids", ids).build())
                    .retrieve()
                    .body(ListingInfo[].class);
            return found == null ? Map.of()
                    : Arrays.stream(found).collect(Collectors.toMap(ListingInfo::id, Function.identity()));
        } catch (RestClientException e) {
            // Without the listing's status we cannot tell if a chat is open, so fail instead of guessing.
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "LISTINGS_UNAVAILABLE",
                    "Listings are not available right now", e);
        }
    }
}
