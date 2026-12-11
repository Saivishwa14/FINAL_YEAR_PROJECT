package com.aiinterview.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class HostedCompilerTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void pollsQueuedJavaJobAndReturnsItsOutput() throws Exception {
        var submission = new AtomicReference<String>();
        var polls = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/runners/create", exchange -> {
            try (exchange) {
                submission.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                respond(exchange, "{\"id\":\"test-run\"}");
            }
        });
        server.createContext("/runners/get_details", exchange -> {
            try (exchange) {
                respond(exchange, polls.incrementAndGet() == 1 ? "{\"status\":\"running\"}"
                        : "{\"status\":\"completed\",\"result\":\"success\",\"exit_code\":\"0\",\"stdout\":\"42\"}");
            }
        });
        server.start();
        try {
            var base = "http://127.0.0.1:" + server.getAddress().getPort();
            var compiler = new HostedCompiler(base);
            var result = compiler.run("java", "class Main {}", "21");
            assertEquals("42", result.output());
            assertEquals("0", result.status());
            assertEquals(2, polls.get());
            assertTrue(submission.get().contains("language=java"));
            assertTrue(submission.get().contains("input=21"));
        } finally {
            server.stop(0);
        }
    }

    private void respond(com.sun.net.httpserver.HttpExchange exchange, String body) throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
    }


}
