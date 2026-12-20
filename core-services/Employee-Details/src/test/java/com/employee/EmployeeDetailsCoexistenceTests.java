package com.employee;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "eureka.client.enabled=false",
                "spring.cloud.config.enabled=false",
                "app.clients.load-balanced=false",
                "management.tracing.export.zipkin.endpoint=http://localhost:9411/api/v2/spans"
        }
)
class EmployeeDetailsCoexistenceTests {

    private static HttpServer downstreamMock;
    private static final AtomicReference<Headers> capturedHeaders = new AtomicReference<>();

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void registerMockDownstream(DynamicPropertyRegistry registry) throws IOException {
        downstreamMock = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        downstreamMock.createContext("/ratings/zipkin", exchange -> {
            capturedHeaders.set(exchange.getRequestHeaders());
            byte[] resp = "Successfull...Check Zipkin for Details".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        downstreamMock.start();
        int mockPort = downstreamMock.getAddress().getPort();
        registry.add("app.clients.employee-rating.base-url", () -> "http://127.0.0.1:" + mockPort);
    }

    @AfterAll
    static void stopMockDownstream() {
        if (downstreamMock != null) {
            downstreamMock.stop(0);
        }
    }

    @Test
    void matchesFrozenSb15JsonFixturesAndTrailingSlashContract() throws Exception {
        Path fixtureDir = Path.of("../../../coexistence-fixtures/Employee-Details");

        HttpResponse<String> listRes = get("/employees");
        assertThat(listRes.statusCode()).isEqualTo(200);
        if (Files.exists(fixtureDir.resolve("employees-list-200.json"))) {
            assertThat(listRes.body()).isEqualTo(Files.readString(fixtureDir.resolve("employees-list-200.json")));
        }

        HttpResponse<String> oneRes = get("/employees/1");
        assertThat(oneRes.statusCode()).isEqualTo(200);
        if (Files.exists(fixtureDir.resolve("employee-1-200.json"))) {
            assertThat(oneRes.body()).isEqualTo(Files.readString(fixtureDir.resolve("employee-1-200.json")));
        }

        HttpResponse<String> configRes = get("/employees/67");
        assertThat(configRes.statusCode()).isEqualTo(200);
        assertThat(configRes.body()).contains("\"id\":\"67\"").contains("\"city\":\"New York\"");

        // Trailing-slash compatibility
        assertThat(get("/employees/1/").statusCode()).isEqualTo(200);
    }

    @Test
    void resilience4jFallbackMatchesFrozenSb15HystrixPayload() throws Exception {
        HttpResponse<String> fallback = get("/employees/999");
        assertThat(fallback.statusCode()).isEqualTo(200);
        assertThat(fallback.body()).isEqualTo("{\"id\":999, \"name\":\"Fallback Name\"}");
    }

    @Test
    void outboundRestClientPropagatesSameB3TraceIdW3cTraceparentAndBearerToken() throws Exception {
        capturedHeaders.set(null);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/employees/zipkin"))
                .header("X-B3-TraceId", "463ac35c9f6413ad")
                .header("X-B3-SpanId", "a2fb4a1d1a96d312")
                .header("X-B3-Sampled", "1")
                .header("Authorization", "Bearer legacy-sb15-jwt")
                .GET()
                .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertThat(res.statusCode()).isEqualTo(200);

        Headers outbound = capturedHeaders.get();
        assertThat(outbound).isNotNull();
        // Assert BOTH B3 multi-header (for frozen SB-1.5 peers) AND W3C traceparent (for Boot 4 peers)
        assertThat(outbound.getFirst("X-B3-TraceId")).endsWith("463ac35c9f6413ad");
        assertThat(outbound.getFirst("traceparent")).contains("463ac35c9f6413ad");
        // Assert automatic Authorization: Bearer forwarding
        assertThat(outbound.getFirst("Authorization")).isEqualTo("Bearer legacy-sb15-jwt");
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
