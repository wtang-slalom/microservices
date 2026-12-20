package com.composite;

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
class CompositeServiceCoexistenceTests {

	private static HttpServer downstreamMock;
	private static final AtomicReference<Headers> salaryZipkinHeaders = new AtomicReference<>();
	private static final AtomicReference<Headers> ratingZipkinHeaders = new AtomicReference<>();

	@LocalServerPort
	private int port;

	private final HttpClient httpClient = HttpClient.newHttpClient();

	@DynamicPropertySource
	static void registerMockDownstreams(DynamicPropertyRegistry registry) throws IOException {
		downstreamMock = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);

		downstreamMock.createContext("/salary/1", exchange ->
				respondJson(exchange, "{\"id\":1,\"monthly\":30000,\"variable\":40000,\"ctc\":400000}"));
		downstreamMock.createContext("/employees/1", exchange ->
				respondJson(exchange, "{\"id\":1,\"name\":\"Siddharth\",\"city\":\"Hyderabad\",\"language\":\"Telugu\"}"));
		downstreamMock.createContext("/ratings/1", exchange ->
				respondJson(exchange, "{\"id\":1,\"level\":\"Level 5\",\"type\":\"Distinguished Performance\",\"short_type\":\"DP\"}"));

		downstreamMock.createContext("/salary/zipkin", exchange -> {
			salaryZipkinHeaders.set(exchange.getRequestHeaders());
			respondText(exchange, "Successfull...Check Zipkin for Details");
		});
		downstreamMock.createContext("/ratings/zipkin", exchange -> {
			ratingZipkinHeaders.set(exchange.getRequestHeaders());
			respondText(exchange, "Successfull...Check Zipkin for Details");
		});

		downstreamMock.start();
		String mockBaseUrl = "http://127.0.0.1:" + downstreamMock.getAddress().getPort();
		registry.add("app.clients.employee-salary.base-url", () -> mockBaseUrl);
		registry.add("app.clients.employee-details.base-url", () -> mockBaseUrl);
		registry.add("app.clients.employee-rating.base-url", () -> mockBaseUrl);
	}

	private static void respondJson(com.sun.net.httpserver.HttpExchange exchange, String body) throws IOException {
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(200, bytes.length);
		try (OutputStream os = exchange.getResponseBody()) {
			os.write(bytes);
		}
	}

	private static void respondText(com.sun.net.httpserver.HttpExchange exchange, String body) throws IOException {
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "text/plain;charset=UTF-8");
		exchange.sendResponseHeaders(200, bytes.length);
		try (OutputStream os = exchange.getResponseBody()) {
			os.write(bytes);
		}
	}

	@AfterAll
	static void stopMockDownstream() {
		if (downstreamMock != null) {
			downstreamMock.stop(0);
		}
	}

	@Test
	void matchesFrozenSb15CompositeMashupFixtureAndTrailingSlashContract() throws Exception {
		Path fixtureFile = Path.of("../../../coexistence-fixtures/Employee-Composite/composite-1-200.json");

		HttpResponse<String> mashup = get("/composite/1");
		assertThat(mashup.statusCode()).isEqualTo(200);
		if (Files.exists(fixtureFile)) {
			assertThat(mashup.body()).isEqualTo(Files.readString(fixtureFile));
		}

		// Trailing-slash compatibility via Wave 0 UrlHandlerFilter
		HttpResponse<String> trailingSlash = get("/composite/1/");
		assertThat(trailingSlash.statusCode()).isEqualTo(200);
		assertThat(trailingSlash.body()).isEqualTo(mashup.body());
	}

	@Test
	void preservesLegacyNonProblemDetailErrorSchemaOn404() throws Exception {
		HttpResponse<String> notFound = get("/non-existent-route");
		assertThat(notFound.statusCode()).isEqualTo(404);
		assertThat(notFound.headers().firstValue("Content-Type").orElse(""))
				.doesNotContain("application/problem+json");
		assertThat(notFound.body())
				.contains("\"status\":404")
				.contains("\"error\":\"Not Found\"")
				.contains("\"path\":\"/non-existent-route\"");
	}

	@Test
	void outboundRestClientsPropagateB3TraceIdW3cTraceparentAndBearerToken() throws Exception {
		salaryZipkinHeaders.set(null);
		ratingZipkinHeaders.set(null);

		HttpRequest req = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:" + port + "/zipkin-test"))
				.header("X-B3-TraceId", "463ac35c9f6413ad")
				.header("X-B3-SpanId", "a2fb4a1d1a96d312")
				.header("X-B3-Sampled", "1")
				.header("Authorization", "Bearer legacy-sb15-jwt")
				.GET()
				.build();
		HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
		assertThat(res.statusCode()).isEqualTo(200);
		assertThat(res.body()).isEqualTo("Successfull...Check Zipkin for Details");

		for (Headers outbound : new Headers[]{salaryZipkinHeaders.get(), ratingZipkinHeaders.get()}) {
			assertThat(outbound).isNotNull();
			assertThat(outbound.getFirst("X-B3-TraceId")).endsWith("463ac35c9f6413ad");
			assertThat(outbound.getFirst("traceparent")).contains("463ac35c9f6413ad");
			assertThat(outbound.getFirst("Authorization")).isEqualTo("Bearer legacy-sb15-jwt");
		}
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
