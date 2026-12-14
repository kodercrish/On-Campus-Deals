package com.oncampusdeals.marketplace.advice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.oncampusdeals.marketplace.common.RequestIdFilter;
import com.oncampusdeals.marketplace.listing.Category;
import com.oncampusdeals.marketplace.listing.Condition;

class MlServiceClientTest {

    private static final String BASE = "http://ml.test";

    private MockRestServiceServer server;
    private MlServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new MlServiceClient(builder.build(), new CircuitBreaker(3, Duration.ofSeconds(30), Clock.systemUTC()));
    }

    @AfterEach
    void clearLogContext() {
        MDC.clear();
    }

    @Test
    void aPriceSuggestionIsReadFromTheSnakeCaseAnswer() {
        server.expect(requestTo(BASE + "/predict/price"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("\"category\":\"CYCLES\"")))
                .andExpect(content().string(containsString("\"condition\":\"USED\"")))
                .andRespond(withSuccess("""
                        {"suggested_price":4140.0,"low":3380.0,"high":4890.0,"model_version":"v7","extra":1}""",
                        MediaType.APPLICATION_JSON));

        var suggestion = client.suggestPrice("Hero cycle", "Used", Category.CYCLES, Condition.USED);

        assertThat(suggestion).contains(new PriceSuggestion(new BigDecimal("4140.0"), new BigDecimal("3380.0"),
                new BigDecimal("4890.0"), "v7"));
    }

    @Test
    void aVerdictIsRead() {
        server.expect(requestTo(BASE + "/moderate"))
                .andRespond(withSuccess("{\"flagged\":true,\"score\":0.99,\"model_version\":\"m3\"}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.moderate("Cheap laptop", "Pay advance")).contains(new ModerationVerdict(true, 0.99, "m3"));
    }

    @Test
    void theRequestIdIsPassedOnSoOneRequestCanBeFollowedAcrossServices() {
        MDC.put(RequestIdFilter.MDC_KEY, "req-77");
        server.expect(requestTo(BASE + "/moderate"))
                .andExpect(header(RequestIdFilter.HEADER, "req-77"))
                .andRespond(withSuccess("{\"flagged\":false,\"score\":0.01,\"model_version\":\"m3\"}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.moderate("Desk lamp", "")).isPresent();
        server.verify();
    }

    @Test
    void whenTheMlServiceFailsThereIsSimplyNoAdvice() {
        server.expect(requestTo(BASE + "/predict/price")).andRespond(withServerError());
        server.expect(requestTo(BASE + "/moderate")).andRespond(withServerError());

        assertThat(client.suggestPrice("x", "", Category.OTHER, Condition.NEW)).isEmpty();
        assertThat(client.moderate("x", "")).isEmpty();
    }

    @Test
    void afterThreeFailuresItStopsCallingUntilThePauseIsOver() {
        server.expect(org.springframework.test.web.client.ExpectedCount.times(3), requestTo(BASE + "/moderate"))
                .andRespond(withServerError());

        for (int i = 0; i < 6; i++) {
            assertThat(client.moderate("x", "")).isEmpty();
        }

        server.verify();   // exactly three real calls; the other three were skipped
    }

    @Test
    void withoutAnMlServiceConfiguredNothingIsCalled() {
        MlServiceClient off = new MlServiceClient(null, new CircuitBreaker(3, Duration.ofSeconds(30), Clock.systemUTC()));

        assertThat(off.moderate("x", "")).isEmpty();
        assertThat(off.suggestPrice("x", "", Category.OTHER, Condition.NEW)).isEmpty();
    }
}
