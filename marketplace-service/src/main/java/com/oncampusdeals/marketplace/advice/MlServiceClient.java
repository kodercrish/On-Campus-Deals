package com.oncampusdeals.marketplace.advice;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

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
}
