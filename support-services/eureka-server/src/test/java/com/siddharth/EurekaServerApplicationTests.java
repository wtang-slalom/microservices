package com.siddharth;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.zipkin.tracing.endpoint=http://localhost:9411/api/v2/spans"
)
class EurekaServerApplicationTests {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void servesEurekaAppsWithAndWithoutTrailingSlashForSb15Clients() throws Exception {
        HttpResponse<String> noSlash = get("/eureka/apps", "application/json");
        assertThat(noSlash.statusCode()).isEqualTo(200);
        assertThat(noSlash.body()).contains("applications");

        // Frozen SB-1.5 Eureka 1.x clients call /eureka/apps/ with trailing slash
        HttpResponse<String> withSlash = get("/eureka/apps/", "application/json");
        assertThat(withSlash.statusCode()).isEqualTo(200);
        assertThat(withSlash.body()).contains("applications");
    }

    @Test
    void exposesOpenShiftLivenessAndReadinessProbes() throws Exception {
        HttpResponse<String> liveness = get("/actuator/health/liveness", "application/json");
        HttpResponse<String> readiness = get("/actuator/health/readiness", "application/json");

        assertThat(liveness.statusCode()).isEqualTo(200);
        assertThat(liveness.body()).contains("\"status\":\"UP\"");
        assertThat(readiness.statusCode()).isEqualTo(200);
        assertThat(readiness.body()).contains("\"status\":\"UP\"");
    }

    private HttpResponse<String> get(String path, String accept) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Accept", accept)
                .GET()
                .build();
        return httpClient.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
