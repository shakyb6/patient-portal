package com.patientportal.domain.triage.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TriageValueObjectsTest {
    @ParameterizedTest
    @CsvSource({
            "0, ROUTINE", "30, ROUTINE",
            "31, SOON", "60, SOON",
            "61, URGENT", "80, URGENT",
            "81, EMERGENCY", "100, EMERGENCY"
    })
    void derivesTheProvisionalBandAtEachBoundary(int value, UrgencyBand band) {
        UrgencyScore score = new UrgencyScore(value);
        TriageResult result = new TriageResult(score);

        assertThat(score.band()).isEqualTo(band);
        assertThat(result.urgencyScore()).isEqualTo(score);
        assertThat(result.urgencyBand()).isEqualTo(band);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 101})
    void rejectsScoresOutsideTheRange(int value) {
        assertThatThrownBy(() -> new UrgencyScore(value)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resultRequiresAnUrgencyScore() {
        assertThatThrownBy(() -> new TriageResult(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void auditEntryRequiresAnEventTimestampAndAppropriateReason() {
        Instant now = Instant.parse("2026-12-08T12:00:00Z");

        assertThatThrownBy(() -> new TriageAuditEntry(null, now, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TriageAuditEntry(TriageAuditEvent.STARTED, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TriageAuditEntry(TriageAuditEvent.MARKED_PENDING_REVIEW, now, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TriageAuditEntry(TriageAuditEvent.REFERRED, now, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TriageAuditEntry(
                TriageAuditEvent.COMPLETED, now, TriageReasonCode.REVIEW_REQUIRED))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
