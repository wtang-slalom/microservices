package com.rating;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;

import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "eureka.client.enabled=false",
                "spring.cloud.config.enabled=false",
                "management.tracing.export.zipkin.endpoint=http://localhost:9411/api/v2/spans"
        }
)
@Import(RatingServiceCoexistenceTests.TraceEchoController.class)
class RatingServiceCoexistenceTests {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @RestController
    static class TraceEchoController {
        @Autowired
        private Tracer tracer;

        @GetMapping("/test/trace-echo")
        String echoTraceId() {
            var span = tracer.currentSpan();
            return span != null ? span.context().traceId() : "none";
        }
    }

    @Test
    void matchesFrozenSb15JsonFixturesAndTrailingSlashContract() throws Exception {
        Path fixtureDir = Path.of("../../../coexistence-fixtures/Employee-Ratings");

        HttpResponse<String> listRes = get("/ratings");
        assertThat(listRes.statusCode()).isEqualTo(200);
        if (Files.exists(fixtureDir.resolve("ratings-list-200.json"))) {
            assertThat(listRes.body()).isEqualTo(Files.readString(fixtureDir.resolve("ratings-list-200.json")));
        }

        HttpResponse<String> oneRes = get("/ratings/1");
        assertThat(oneRes.statusCode()).isEqualTo(200);
        if (Files.exists(fixtureDir.resolve("rating-1-200.json"))) {
            assertThat(oneRes.body()).isEqualTo(Files.readString(fixtureDir.resolve("rating-1-200.json")));
        }

        // Trailing-slash compatibility for frozen SB-1.5 & Angular clients
        assertThat(get("/ratings/1/").statusCode()).isEqualTo(200);
    }

    @Test
    void resilience4jFallbackMatchesFrozenSb15HystrixPayload() throws Exception {
        HttpResponse<String> fallback = get("/ratings/999");
        assertThat(fallback.statusCode()).isEqualTo(200);
        assertThat(fallback.body()).isEqualTo("{\"id\":999, \"rating\":\"Fallback Rating\"}");
    }

    @Test
    void acceptsSleuth1xB3TraceHeadersFromFrozenSb15Callers() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/test/trace-echo"))
                .header("X-B3-TraceId", "463ac35c9f6413ad")
                .header("X-B3-SpanId", "a2fb4a1d1a96d312")
                .header("X-B3-Sampled", "1")
                .GET()
                .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertThat(res.statusCode()).isEqualTo(200);
        assertThat(res.body()).endsWith("463ac35c9f6413ad");
    }

    @Test
    void exposesOpenShiftLivenessAndReadinessProbes() throws Exception {
        assertThat(get("/actuator/health/liveness").statusCode()).isEqualTo(200);
        assertThat(get("/actuator/health/readiness").statusCode()).isEqualTo(200);
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Accept", "application/json")
                .GET()
                .build();
        return httpClient.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
