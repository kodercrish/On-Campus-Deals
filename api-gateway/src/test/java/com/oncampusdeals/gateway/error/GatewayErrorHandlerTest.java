package com.oncampusdeals.gateway.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.ObjectMapper;

class GatewayErrorHandlerTest {

    private final GatewayErrorHandler handler = new GatewayErrorHandler(new ErrorResponseWriter(new ObjectMapper()));

    @Test
    void statusFromAResponseStatusExceptionIsKept() {
        assertThat(GatewayErrorHandler.statusOf(new ResponseStatusException(HttpStatus.NOT_FOUND)))
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void aServiceThatRefusesTheConnectionIs503() {
        Throwable failure = new RuntimeException("proxy failed", new ConnectException("Connection refused"));

        assertThat(GatewayErrorHandler.statusOf(failure)).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void aServiceNameThatDoesNotResolveIs503() {
        Throwable failure = new RuntimeException("proxy failed", new UnknownHostException("chat-service"));

        assertThat(GatewayErrorHandler.statusOf(failure)).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void aServiceThatIsTooSlowIs504() {
        Throwable failure = new RuntimeException("proxy failed", new TimeoutException("no answer"));

        assertThat(GatewayErrorHandler.statusOf(failure)).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
    }

    @Test
    void anythingElseIs500() {
        assertThat(GatewayErrorHandler.statusOf(new IllegalStateException("boom")))
                .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void unauthorizedUsesTheUnauthenticatedCode() {
        assertThat(GatewayErrorHandler.codeOf(HttpStatus.UNAUTHORIZED)).isEqualTo("UNAUTHENTICATED");
        assertThat(GatewayErrorHandler.codeOf(HttpStatus.NOT_FOUND)).isEqualTo("NOT_FOUND");
    }

    @Test
    void errorsAreWrittenAsJson() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/nothing"));

        handler.handle(exchange, new ResponseStatusException(HttpStatus.NOT_FOUND)).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(exchange.getResponse().getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThat(exchange.getResponse().getBodyAsString().block())
                .contains("\"status\":404")
                .contains("\"code\":\"NOT_FOUND\"")
                .contains("\"message\":\"Not found\"");
    }
}
