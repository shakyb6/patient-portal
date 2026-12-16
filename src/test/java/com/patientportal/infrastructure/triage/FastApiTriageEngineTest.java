package com.patientportal.infrastructure.triage;

import com.patientportal.application.triage.TriageEngine;
import com.patientportal.application.triage.TriageEngineUnavailableException;
import com.patientportal.domain.appointment.model.VisitType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FastApiTriageEngineTest {
    private static final TriageEngine.Input INPUT = new TriageEngine.Input(VisitType.CONSULTATION, "cough",
            null, null, 35, null, List.of(), false, null, List.of());

    @Test
    void sendsOnlyTheClinicalFieldsIncludingNullsAndEmptyLists() throws Exception {
        try (var stub = new TriageHttpStub(200, "{\"urgencyScore\":45}", Duration.ZERO);
             var spring = context("dev", Map.of("portal.triage.engine", "fastapi",
                     "portal.triage.fastapi.base-url", stub.baseUrl()))) {
            spring.refresh();
            var engine = spring.getBean(TriageEngine.class);
            assertThat(engine.score(INPUT)).isEqualTo(45);
            var mapper = new JsonMapper();
            assertThat(stub.requests()).singleElement().satisfies(request ->
                    assertThat(mapper.readTree(request)).isEqualTo(mapper.readTree("""
                            {"visitType":"CONSULTATION","reasonForVisit":"cough","symptoms":null,
                             "symptomDuration":null,"age":35,"pregnant":null,"chronicConditions":[],
                             "takingMedication":false,"currentMedications":null,"allergies":[]}
                            """)));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "null", "[]", "{}", "{\"urgencyScore\":null}",
            "{\"urgencyScore\":true}", "{\"urgencyScore\":\"45\"}", "{\"urgencyScore\":45.0}",
            "{\"urgencyScore\":-1}", "{\"urgencyScore\":101}", "{\"urgencyScore\":2147483648}",
            "{\"urgencyScore\":45,\"band\":\"SOON\"}", "{\"urgencyScore\":45,\"urgencyScore\":90}",
            "{\"urgencyScore\":45} {}"})
    void rejectsMalformedSuccessfulResponses(String body) throws Exception {
        try (var stub = new TriageHttpStub(200, body, Duration.ZERO)) {
            assertThat(stub.engine(Duration.ofSeconds(2)).score(INPUT)).isNull();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {307, 422, 503})
    void failsHttpErrorsWithoutRetryOrRedirect(int status) throws Exception {
        try (var stub = new TriageHttpStub(status, "{\"urgencyScore\":45}", Duration.ZERO)) {
            assertThatThrownBy(() -> stub.engine(Duration.ofSeconds(2)).score(INPUT))
                    .isInstanceOf(TriageEngineUnavailableException.class);
            assertThat(stub.requests()).hasSize(1);
        }
    }

    @Test
    void timesOutAfterHeadersWhenTheBodyStalls() throws Exception {
        try (var stub = new TriageHttpStub(200, "{\"urgencyScore\":45}", Duration.ofSeconds(3))) {
            assertThatThrownBy(() -> stub.engine(Duration.ofMillis(300)).score(INPUT))
                    .isInstanceOf(TriageEngineUnavailableException.class);
            assertThat(stub.requests()).hasSize(1);
        }
    }

    @Test
    void usesTheMockByDefaultAndOnExplicitSwitchBack() throws Exception {
        try (var normal = context(null, Map.of()); var dev = context("dev", Map.of("portal.triage.engine", "mock"))) {
            normal.refresh();
            dev.refresh();
            assertThat(normal.getBean(TriageEngine.class).score(INPUT)).isEqualTo(50);
            assertThat(dev.getBean(TriageEngine.class)).isInstanceOf(MockTriageEngine.class);
        }
    }

    @Test
    void rejectsFastApiOutsideExplicitDevIncludingADefaultDevProfile() {
        try (var spring = context(null, Map.of("portal.triage.engine", "fastapi"))) {
            spring.getEnvironment().setDefaultProfiles("dev");
            assertThatThrownBy(spring::refresh).isInstanceOf(BeanCreationException.class)
                    .hasRootCauseMessage("FastAPI triage requires the explicitly active dev profile");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://example.com", "https://127.0.0.1", "http://127.0.0.1/other",
            "http://127.0.0.1/?query", "http://user@127.0.0.1"})
    void rejectsUnsupportedBaseUrls(String url) {
        try (var spring = context("dev", Map.of("portal.triage.engine", "fastapi",
                "portal.triage.fastapi.base-url", url))) {
            assertThatThrownBy(spring::refresh).isInstanceOf(BeanCreationException.class)
                    .hasRootCauseMessage("FastAPI triage requires an HTTP base URL on 127.0.0.1");
        }
    }

    @Test
    void rejectsNonpositiveTimeout() {
        try (var spring = context("dev", Map.of("portal.triage.engine", "fastapi",
                "portal.triage.fastapi.read-timeout-ms", "0"))) {
            assertThatThrownBy(spring::refresh).isInstanceOf(BeanCreationException.class)
                    .hasRootCauseMessage("FastAPI triage timeouts must be positive");
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "PORTAL_TRIAGE_SMOKE_URL", matches = "http://127\\.0\\.0\\.1:\\d+")
    void callsTheRealLocalFastApiFromSpring() throws Exception {
        var url = URI.create(System.getenv("PORTAL_TRIAGE_SMOKE_URL"));
        try (var spring = context("dev", Map.of("portal.triage.engine", "fastapi",
                "portal.triage.fastapi.base-url", url.toString()))) {
            spring.refresh();
            assertThat(spring.getBean(TriageEngine.class).score(INPUT)).isEqualTo(45);
        }
    }

    private static AnnotationConfigApplicationContext context(String profile, Map<String, Object> properties) {
        var context = new AnnotationConfigApplicationContext();
        if (profile != null) {
            context.getEnvironment().setActiveProfiles(profile);
        }
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("triage-test", properties));
        context.register(TriageEngineConfig.class);
        return context;
    }
}
