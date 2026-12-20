package com.service.config;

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
class ConfigServiceApplicationTests {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void servesSb15WireCompatibleConfigEnvironmentJson() throws Exception {
        HttpResponse<String> res = get("/employee-details/default");
        assertThat(res.statusCode()).isEqualTo(200);
        assertThat(res.body())
                .contains("\"name\":\"employee-details\"")
                .contains("\"profiles\":[\"default\"]")
                .contains("\"propertySources\"")
                .contains("\"city\":\"New York\"")
                .contains("\"language\":\"Java\"");

        // Verify trailing-slash and dotted service names (turbine.stream) used by SB-1.5 clients
        assertThat(get("/employee-details/default/").statusCode()).isEqualTo(200);
        assertThat(get("/turbine.stream/default").statusCode()).isEqualTo(200);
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
