package com.example.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DemoApplicationTests {

    @LocalServerPort
    private int port;

    @Test
    void pingReturnsPong() throws Exception {
        var client = HttpClient.newHttpClient();
        var request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/ping"))
            .GET()
            .build();

        var response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("pong");
    }

    @Test
    void whoamiReturnsPodName() throws Exception {
        var client = HttpClient.newHttpClient();
        var request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/whoami"))
            .GET()
            .build();

        var response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).startsWith("pong from ");
    }

    @Test
    void correlationIdEchoedAndGenerated() throws Exception {
        var client = HttpClient.newHttpClient();
        var withHeader = client.send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/ping"))
            .header("X-Correlation-Id", "test-corr-42").GET().build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(withHeader.headers().firstValue("X-Correlation-Id")).contains("test-corr-42");

        var generated = client.send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/ping"))
            .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertThat(generated.headers().firstValue("X-Correlation-Id")).isPresent();
    }

    @Test
    void actuatorHealthAndPrometheus() throws Exception {
        var client = HttpClient.newHttpClient();
        var health = client.send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/actuator/health"))
            .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(health.body()).contains("\"UP\"");

        var prometheus = client.send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/actuator/prometheus"))
            .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertThat(prometheus.statusCode()).isEqualTo(200);
        assertThat(prometheus.body()).contains("jvm_memory_used_bytes");
    }
}
