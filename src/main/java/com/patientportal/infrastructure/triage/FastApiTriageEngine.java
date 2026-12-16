package com.patientportal.infrastructure.triage;

import com.patientportal.application.triage.TriageEngine;
import com.patientportal.application.triage.TriageEngineUnavailableException;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;

final class FastApiTriageEngine implements TriageEngine {
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private final RestClient client;
    private final URI endpoint;

    FastApiTriageEngine(URI endpoint, Duration connectTimeout, Duration readTimeout) {
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .proxy(HttpClient.Builder.NO_PROXY)
                .build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(readTimeout);
        this.client = RestClient.builder().requestFactory(factory).build();
        this.endpoint = endpoint;
    }

    @Override
    public Integer score(Input input) throws TriageEngineUnavailableException {
        byte[] response;
        try {
            response = client.post().uri(endpoint).contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON).body(input).retrieve()
                    .onStatus(status -> !status.is2xxSuccessful(), (request, rejected) -> {
                        throw new RestClientException("FastAPI returned an unsuccessful status");
                    })
                    .body(byte[].class);
        } catch (RestClientException unavailable) {
            throw new TriageEngineUnavailableException("FastAPI triage is unavailable");
        }

        if (response == null) {
            return null;
        }
        try {
            JsonNode body = JSON.readTree(response);
            JsonNode score = body.path("urgencyScore");
            if (!body.isObject() || body.size() != 1 || !score.isIntegralNumber() || !score.canConvertToInt()) {
                return null;
            }
            int value = score.intValue();
            return value >= 0 && value <= 100 ? value : null;
        } catch (JacksonException invalid) {
            return null;
        }
    }
}
