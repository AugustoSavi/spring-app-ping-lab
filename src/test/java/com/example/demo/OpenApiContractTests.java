package com.example.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

/**
 * Contract gate: the committed {@code openapi.yaml} is the source of truth;
 * the spec served by springdoc at {@code /v3/api-docs} must mirror it
 * (paths, operationIds, info title/version and the 200 text/plain examples).
 * Any drift fails the build.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OpenApiContractTests {

    @LocalServerPort
    private int port;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void servedSpecMirrorsCommittedOpenApiYaml() throws Exception {
        Map<String, Object> committed;
        try (InputStream in = new ClassPathResource("openapi.yaml").getInputStream()) {
            committed = new Yaml().load(in);
        }

        var request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/v3/api-docs")).GET().build();
        var response = HttpClient.newHttpClient()
            .send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);

        JsonNode served = mapper.readTree(response.body());
        Map<String, Object> committedPaths = castMap(committed.get("paths"));
        assertThat(fieldNames(served.path("paths"))).isEqualTo(committedPaths.keySet());

        Map<String, Object> committedInfo = castMap(committed.get("info"));
        assertThat(served.path("info").path("title").asText())
            .isEqualTo(String.valueOf(committedInfo.get("title")));
        assertThat(served.path("info").path("version").asText())
            .isEqualTo(String.valueOf(committedInfo.get("version")));

        for (String path : committedPaths.keySet()) {
            Map<String, Object> committedGet = castMap(castMap(committedPaths.get(path)).get("get"));
            JsonNode servedGet = served.path("paths").path(path).path("get");
            assertThat(servedGet.path("operationId").asText()).as(path)
                .isEqualTo(String.valueOf(committedGet.get("operationId")));

            Map<String, Object> committedResponses = castMap(committedGet.get("responses"));
            Map<String, Object> committed200 = castMap(committedResponses.get("200"));
            Map<String, Object> committedContent =
                castMap(castMap(committed200.get("content")).get("text/plain"));
            Map<String, Object> committedSchema = castMap(committedContent.get("schema"));
            String committedExample = String.valueOf(committedSchema.get("example"));

            JsonNode servedExample = servedGet.path("responses").path("200")
                .path("content").path("text/plain").path("schema").path("example");
            assertThat(servedExample.asText()).as(path + " 200 example")
                .isEqualTo(committedExample);
        }
    }

    private static Set<String> fieldNames(JsonNode node) {
        java.util.Iterator<String> it = node.fieldNames();
        return java.util.stream.StreamSupport.stream(
                java.util.Spliterators.spliteratorUnknownSize(it, java.util.Spliterator.ORDERED), false)
            .collect(Collectors.toSet());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object value) {
        return (Map<String, Object>) value;
    }
}
