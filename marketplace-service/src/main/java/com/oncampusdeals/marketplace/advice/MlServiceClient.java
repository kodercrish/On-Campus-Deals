package com.oncampusdeals.marketplace.advice;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.oncampusdeals.marketplace.common.RequestIdFilter;
import com.oncampusdeals.marketplace.common.ServiceProperties;
import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;
import com.oncampusdeals.marketplace.listing.Listing;

/** Asks the ML service. Short timeouts and a circuit breaker: a slow or dead ML service never holds up a listing. */
@Component
public class MlServiceClient implements ListingAdvisor {

    private static final Logger log = LoggerFactory.getLogger(MlServiceClient.class);

    private final RestClient http;           // null when the ML service is not configured
    private final CircuitBreaker breaker;

    @Autowired
    public MlServiceClient(ServiceProperties services, Clock clock) {
        this(services.mlEnabled() ? build(services) : null, new CircuitBreaker(3, Duration.ofSeconds(30), clock));
    }

    // Tests pass their own HTTP client and breaker.
    MlServiceClient(RestClient http, CircuitBreaker breaker) {
        this.http = http;
        this.breaker = breaker;
    }

    private static RestClient build(ServiceProperties services) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(500);
        factory.setReadTimeout(1500);
        return RestClient.builder().baseUrl(services.mlUrl().toString()).requestFactory(factory).build();
    }

    @Override
    public Optional<PriceSuggestion> suggestPrice(String title, String description, Category category, Condition condition) {
        Map<String, String> body = Map.of("title", title, "description", description,
                "category", category.name(), "condition", condition.name());
        return call("/predict/price", body, PriceAnswer.class)
                .map(a -> new PriceSuggestion(a.suggestedPrice(), a.low(), a.high(), a.modelVersion()));
    }

    @Override
    public Optional<ModerationVerdict> moderate(String title, String description) {
        return call("/moderate", Map.of("title", title, "description", description), ModerationAnswer.class)
                .map(a -> new ModerationVerdict(a.flagged(), a.score(), a.modelVersion()));
    }

    @Override
    public Optional<CategoryGuess> guessCategory(String title, String description) {
        return call("/predict/category", Map.of("title", title, "description", description), CategoryAnswer.class)
                .map(a -> new CategoryGuess(a.category(), a.confidence(), a.modelVersion()));
    }

    @Override
    public Map<UUID, Deal> rateDeals(Collection<Listing> listings) {
        if (listings.isEmpty()) {
            return Map.of();
        }
        List<Map<String, Object>> items = listings.stream()
                .map(l -> Map.<String, Object>of("id", l.getId().toString(), "title", l.getTitle(),
                        "description", textOf(l), "category", l.getCategory().name(),
                        "condition", l.getCondition().name(), "price", l.getPrice()))
                .toList();
        return call("/predict/deals", Map.of("items", items), DealsAnswer.class)
                .map(a -> a.deals().stream().collect(
                        Collectors.toMap(d -> UUID.fromString(d.id()), d -> new Deal(d.rating(), d.fairPrice()))))
                .orElseGet(Map::of);
    }

    @Override
    public List<UUID> similarTo(Listing target, Collection<Listing> candidates, int limit) {
        return closest(forSimilarity(target, false), candidates, limit);
    }

    @Override
    public List<UUID> relatedTo(String searchText, Category category, Collection<Listing> candidates, int limit) {
        Map<String, Object> target = new HashMap<>();
        target.put("title", searchText.length() > 120 ? searchText.substring(0, 120) : searchText);
        if (category != null) {
            target.put("category", category.name());
        }
        return closest(target, candidates, limit);
    }

    private List<UUID> closest(Map<String, Object> target, Collection<Listing> candidates, int limit) {
        if (candidates.isEmpty()) {
            return List.of();
        }
        Map<String, Object> body = Map.of("target", target,
                "candidates", candidates.stream().map(l -> forSimilarity(l, true)).toList(), "limit", limit);
        return call("/similar", body, SimilarAnswer.class)
                .map(a -> a.matches().stream().map(m -> UUID.fromString(m.id())).toList())
                .orElseGet(List::of);
    }

    private static Map<String, Object> forSimilarity(Listing listing, boolean withId) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("title", listing.getTitle());
        fields.put("description", textOf(listing));
        fields.put("category", listing.getCategory().name());
        if (withId) {
            fields.put("id", listing.getId().toString());
        }
        return fields;
    }

    private static String textOf(Listing listing) {
        return listing.getDescription() == null ? "" : listing.getDescription();
    }

    private <T> Optional<T> call(String path, Object body, Class<T> answer) {
        if (http == null || !breaker.allowsCalls()) {
            return Optional.empty();
        }
        try {
            String requestId = MDC.get(RequestIdFilter.MDC_KEY);
            T result = http.post().uri(path)
                    .headers(h -> {
                        if (requestId != null) {
                            h.set(RequestIdFilter.HEADER, requestId);
                        }
                    })
                    .body(body).retrieve().body(answer);
            breaker.succeeded();
            return Optional.ofNullable(result);
        } catch (RestClientException e) {
            breaker.failed();
            log.warn("ML service call {} failed, carrying on without advice: {}", path, e.getMessage());
            return Optional.empty();
        }
    }

    // The ML service answers in snake_case.
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PriceAnswer(@JsonProperty("suggested_price") BigDecimal suggestedPrice, BigDecimal low, BigDecimal high,
            @JsonProperty("model_version") String modelVersion) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ModerationAnswer(boolean flagged, double score, @JsonProperty("model_version") String modelVersion) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record CategoryAnswer(Category category, double confidence, @JsonProperty("model_version") String modelVersion) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DealsAnswer(List<DealAnswer> deals) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DealAnswer(String id, DealRating rating, @JsonProperty("fair_price") BigDecimal fairPrice) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SimilarAnswer(List<SimilarMatch> matches) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SimilarMatch(String id) {
    }
}
