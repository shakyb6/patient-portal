package com.patientportal.infrastructure.triage;

import com.patientportal.application.triage.TriageEngine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.time.Duration;
import java.util.Arrays;

@Configuration(proxyBeanMethods = false)
public class TriageEngineConfig {
    @Bean
    TriageEngine triageEngine(
            Environment environment,
            @Value("${portal.triage.engine:mock}") String engine,
            @Value("${portal.triage.fastapi.base-url:http://127.0.0.1:8000}") String baseUrl,
            @Value("${portal.triage.fastapi.connect-timeout-ms:500}") int connectTimeoutMs,
            @Value("${portal.triage.fastapi.read-timeout-ms:2000}") int readTimeoutMs
    ) {
        return switch (engine) {
            case "mock" -> new MockTriageEngine();
            case "fastapi" -> {
                if (!Arrays.asList(environment.getActiveProfiles()).contains("dev")) {
                    throw new IllegalStateException("FastAPI triage requires the explicitly active dev profile");
                }
                URI uri;
                try {
                    uri = URI.create(baseUrl);
                } catch (IllegalArgumentException invalidUrl) {
                    throw new IllegalArgumentException("Invalid FastAPI triage base URL");
                }
                if (!"http".equals(uri.getScheme()) || !"127.0.0.1".equals(uri.getHost())
                        || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null
                        || !(uri.getPath().isEmpty() || "/".equals(uri.getPath()))
                        || uri.getPort() == 0 || uri.getPort() > 65535) {
                    throw new IllegalArgumentException("FastAPI triage requires an HTTP base URL on 127.0.0.1");
                }
                if (connectTimeoutMs <= 0 || readTimeoutMs <= 0) {
                    throw new IllegalArgumentException("FastAPI triage timeouts must be positive");
                }
                yield new FastApiTriageEngine(uri.resolve("/predict"), Duration.ofMillis(connectTimeoutMs),
                        Duration.ofMillis(readTimeoutMs));
            }
            default -> throw new IllegalArgumentException("Unsupported portal.triage.engine value");
        };
    }
}
