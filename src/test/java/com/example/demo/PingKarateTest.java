package com.example.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.intuit.karate.Results;
import com.intuit.karate.Runner;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Runs the Karate feature suite against a real instance of the app on a
 * random port (started here, not via @SpringBootTest, so the port can be
 * handed to karate-config.js through the {@code baseUrl} system property).
 */
class PingKarateTest {

    @Test
    void karateContractSuite() {
        try (ConfigurableApplicationContext context = SpringApplication.run(
                DemoApplication.class, "--server.port=0")) {
            Integer port = context.getEnvironment()
                .getProperty("local.server.port", Integer.class);
            assertTrue(port != null && port > 0, "app did not bind a random port");
            Results results = Runner
                .path("classpath:com/example/demo/karate/ping.feature")
                .systemProperty("baseUrl", "http://127.0.0.1:" + port)
                .parallel(1);
            assertEquals(0, results.getFailCount(),
                () -> "Karate scenarios failed: " + results.getErrorMessages());
        }
    }
}
