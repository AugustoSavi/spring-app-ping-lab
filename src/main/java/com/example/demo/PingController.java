package com.example.demo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contract endpoints. The versioned source of truth is
 * {@code src/main/resources/openapi.yaml}; the springdoc annotations below
 * must mirror it (enforced by {@code OpenApiContractTests} in CI).
 */
@RestController
@Tag(name = "probe", description = "Health/probe endpoints used by the pipeline and the load balancer")
public class PingController {

    @GetMapping(value = "/ping", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Liveness/readiness probe", operationId = "ping")
    @Parameter(name = "X-Correlation-Id", in = ParameterIn.HEADER, required = false,
            description = "Correlation/trace id (echoed back; generated when absent)",
            schema = @Schema(type = "string", example = "3f9c1e62-0000-4000-8000-000000000001"))
    @ApiResponse(responseCode = "200", description = "Pong",
            content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE,
                    schema = @Schema(type = "string", example = "pong")))
    // Endpoint latency is recorded by Micrometer's http.server.requests
    // timer (see application.yml percentiles-histogram), no @Timed needed.
    public String ping() {
        return "pong";
    }

    @GetMapping(value = "/whoami", produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Pod identity (proves which replica answered)", operationId = "whoami")
    @Parameter(name = "X-Correlation-Id", in = ParameterIn.HEADER, required = false,
            description = "Correlation/trace id (echoed back; generated when absent)",
            schema = @Schema(type = "string", example = "3f9c1e62-0000-4000-8000-000000000001"))
    @ApiResponse(responseCode = "200", description = "Pod identity",
            content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE,
                    schema = @Schema(type = "string", example = "pong from spring-app-green-7ccd9b9795-76jzq")))
    public String whoami() {
        String pod = System.getenv("POD_NAME");
        if (pod == null || pod.isBlank()) {
            pod = System.getenv("HOSTNAME");
        }
        if (pod == null || pod.isBlank()) {
            pod = "unknown";
        }
        return "pong from " + pod;
    }
}
