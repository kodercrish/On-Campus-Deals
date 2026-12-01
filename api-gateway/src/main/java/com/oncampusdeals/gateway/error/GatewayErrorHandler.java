package com.oncampusdeals.gateway.error;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;

import com.oncampusdeals.gateway.filter.RequestIdFilter;

import io.netty.handler.timeout.ReadTimeoutException;
import reactor.core.publisher.Mono;

/**
 * Any error in the gateway (no route, service down, timeout, ...) is answered with
 * the same JSON shape, so the frontend has one error format to handle.
 */
@Component
@Order(-2)   // before Spring Boot's default error handler (-1)
public class GatewayErrorHandler implements WebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayErrorHandler.class);

    private final ErrorResponseWriter writer;

    public GatewayErrorHandler(ErrorResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }
        HttpStatus status = statusOf(ex);
        if (status.is5xxServerError()) {
            log.error("requestId={} path={} failed: {}", exchange.getAttribute(RequestIdFilter.ATTRIBUTE),
                    exchange.getRequest().getPath().value(), ex.toString());
        }
        return writer.write(exchange, status, codeOf(status), messageOf(status));
    }

    static HttpStatus statusOf(Throwable ex) {
        if (ex instanceof ResponseStatusException rse) {
            HttpStatus status = HttpStatus.resolve(rse.getStatusCode().value());
            return status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR;
        }
        // Service not running, or its name does not resolve (e.g. no such Kubernetes service).
        if (hasCause(ex, ConnectException.class) || hasCause(ex, UnknownHostException.class)) {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
        if (hasCause(ex, TimeoutException.class) || hasCause(ex, ReadTimeoutException.class)) {
            return HttpStatus.GATEWAY_TIMEOUT;
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    static String codeOf(HttpStatus status) {
        return status == HttpStatus.UNAUTHORIZED ? "UNAUTHENTICATED" : status.name();
    }

    private static String messageOf(HttpStatus status) {
        return switch (status) {
            case NOT_FOUND -> "Not found";
            case SERVICE_UNAVAILABLE -> "Service temporarily unavailable";
            case GATEWAY_TIMEOUT -> "The service took too long to respond";
            case INTERNAL_SERVER_ERROR -> "Something went wrong";
            default -> status.getReasonPhrase();
        };
    }

    private static boolean hasCause(Throwable ex, Class<? extends Throwable> type) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (type.isInstance(t)) {
                return true;
            }
        }
        return false;
    }
}
