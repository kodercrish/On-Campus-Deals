package com.oncampusdeals.gateway.support;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;

/**
 * A tiny HTTP server standing in for the services behind the gateway. It answers every path
 * with {"ok":true}, except /.well-known/jwks.json which serves the given key set, and it
 * remembers the last request it served.
 */
public class StubServer implements AutoCloseable {

    private static final String JWKS_PATH = "/.well-known/jwks.json";

    private final HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicReference<String> lastPath = new AtomicReference<>();
    private final AtomicReference<Headers> lastHeaders = new AtomicReference<>();

    public StubServer(String jwksJson) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            boolean jwks = JWKS_PATH.equals(path);
            if (!jwks) {
                calls.incrementAndGet();
                lastPath.set(path);
                Headers copy = new Headers();
                copy.putAll(exchange.getRequestHeaders());
                lastHeaders.set(copy);
            }
            byte[] body = (jwks ? jwksJson : "{\"ok\":true}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public String jwksUrl() {
        return baseUrl() + JWKS_PATH;
    }

    /** Requests served so far, not counting key downloads. */
    public int calls() {
        return calls.get();
    }

    public String lastPath() {
        return lastPath.get();
    }

    public String lastHeader(String name) {
        Headers headers = lastHeaders.get();
        return headers == null ? null : headers.getFirst(name);
    }

    public void reset() {
        calls.set(0);
        lastPath.set(null);
        lastHeaders.set(null);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
