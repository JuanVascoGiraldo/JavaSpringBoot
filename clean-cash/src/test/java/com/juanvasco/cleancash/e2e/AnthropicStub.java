package com.juanvasco.cleancash.e2e;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Fake Claude Messages API on a local port. Tests choose the status and body that
 * POST /v1/messages answers, so the statement flow runs end to end without a real API key.
 */
public final class AnthropicStub {

    private static final AnthropicStub INSTANCE = new AnthropicStub();

    private final HttpServer server;
    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicReference<String> body = new AtomicReference<>("{}");
    private final AtomicReference<String> lastRequest = new AtomicReference<>();
    private final AtomicInteger calls = new AtomicInteger();

    private AnthropicStub() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        server.createContext("/v1/messages", exchange -> {
            calls.incrementAndGet();
            lastRequest.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)
                    + "\nx-api-key=" + exchange.getRequestHeaders().getFirst("x-api-key"));
            byte[] response = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status.get(), response.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(response);
            }
        });
        server.start();
    }

    public static AnthropicStub get() {
        return INSTANCE;
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Answer with a tool_use block whose input is the given JSON. */
    public void respondWithTool(String toolInputJson) {
        status.set(200);
        body.set("""
                {"id":"msg_test","type":"message","role":"assistant","model":"test","stop_reason":"tool_use",
                 "content":[{"type":"tool_use","id":"toolu_1","name":"registrar_movimientos","input":%s}]}
                """.formatted(toolInputJson));
    }

    public void respondWithError(int httpStatus, String message) {
        status.set(httpStatus);
        body.set("{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\",\"message\":\""
                + message + "\"}}");
    }

    public String lastRequest() {
        return lastRequest.get();
    }

    public int calls() {
        return calls.get();
    }

    public void reset() {
        status.set(200);
        body.set("{}");
        lastRequest.set(null);
        calls.set(0);
    }
}
