package com.patientportal.domain.triage.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TriageAssessmentTest {
    private static final Instant STARTED_AT = Instant.parse("2026-12-08T12:00:00Z");
    private static final TriageResult RESULT = new TriageResult(new UrgencyScore(45));

    @Test
    void startsWithAnAppointmentIdAndAnImmutableStartEvent() {
        TriageAssessment assessment = start();

        assertThat(assessment.getAssessmentId()).isEqualTo("assessment");
        assertThat(assessment.getAppointmentId()).isEqualTo("appointment");
        assertThat(assessment.getStatus()).isEqualTo(TriageAssessmentStatus.IN_PROGRESS);
        assertThat(assessment.getResult()).isEmpty();
        assertThat(assessment.getAuditHistory()).containsExactly(
                new TriageAuditEntry(TriageAuditEvent.STARTED, STARTED_AT, null));
        assertThatThrownBy(() -> assessment.getAuditHistory().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void requiresBothIdsAndAStartTimestamp() {
        assertThatThrownBy(() -> TriageAssessment.start(null, "appointment", STARTED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TriageAssessment.start(" ", "appointment", STARTED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TriageAssessment.start("assessment", null, STARTED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TriageAssessment.start("assessment", "", STARTED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TriageAssessment.start("assessment", "appointment", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void restoreCopiesTheAuditHistoryAndRequiresStateAndResultToMatch() {
        var history = new ArrayList<>(start().getAuditHistory());
        TriageAssessment restored = TriageAssessment.restore(
                "assessment", "appointment", TriageAssessmentStatus.IN_PROGRESS, null, history);
        history.clear();
        assertThat(restored.getAuditHistory()).hasSize(1);

        assertThatThrownBy(() -> TriageAssessment.restore(
                "assessment", "appointment", TriageAssessmentStatus.COMPLETED, null, restored.getAuditHistory()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TriageAssessment.restore(
                "assessment", "appointment", TriageAssessmentStatus.IN_PROGRESS, RESULT, restored.getAuditHistory()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TriageAssessment.restore(
                "assessment", "appointment", TriageAssessmentStatus.PENDING_REVIEW, null, restored.getAuditHistory()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void restoreRejectsInvalidAuditHistoryWithoutReplayingEvents() {
        TriageAuditEntry started = start().getAuditHistory().getFirst();
        TriageAuditEntry retryWithoutReview = new TriageAuditEntry(TriageAuditEvent.RETRIED, STARTED_AT, null);
        TriageAuditEntry earlyReview = new TriageAuditEntry(
                TriageAuditEvent.MARKED_PENDING_REVIEW, STARTED_AT.minusNanos(1), TriageReasonCode.REVIEW_REQUIRED);

        assertThatThrownBy(() -> TriageAssessment.restore(
                "assessment", "appointment", TriageAssessmentStatus.IN_PROGRESS, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TriageAssessment.restore(
                "assessment", "appointment", TriageAssessmentStatus.IN_PROGRESS, null,
                List.of(started, retryWithoutReview)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TriageAssessment.restore(
                "assessment", "appointment", TriageAssessmentStatus.PENDING_REVIEW, null,
                List.of(started, earlyReview)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "DENIED", value = {
            "IN_PROGRESS, PENDING, PENDING_REVIEW",
            "IN_PROGRESS, RETRY, DENIED",
            "IN_PROGRESS, COMPLETE, COMPLETED",
            "IN_PROGRESS, REFER, REFERRED",
            "PENDING_REVIEW, PENDING, DENIED",
            "PENDING_REVIEW, RETRY, IN_PROGRESS",
            "PENDING_REVIEW, COMPLETE, DENIED",
            "PENDING_REVIEW, REFER, REFERRED",
            "COMPLETED, PENDING, DENIED",
            "COMPLETED, RETRY, DENIED",
            "COMPLETED, COMPLETE, DENIED",
            "COMPLETED, REFER, DENIED",
            "REFERRED, PENDING, DENIED",
            "REFERRED, RETRY, DENIED",
            "REFERRED, COMPLETE, DENIED",
            "REFERRED, REFER, DENIED"
    })
    void enforcesEveryLifecycleTransition(
            TriageAssessmentStatus initialStatus, Operation operation, TriageAssessmentStatus expectedStatus) {
        TriageAssessment initial = withStatus(initialStatus);
        int initialAuditSize = initial.getAuditHistory().size();
        Instant occurredAt = STARTED_AT.plusSeconds(2);

        if (expectedStatus == null) {
            assertThatThrownBy(() -> operation.apply(initial, occurredAt))
                    .isInstanceOf(IllegalStateException.class);
        } else {
            TriageAssessment updated = operation.apply(initial, occurredAt);
            assertThat(updated.getStatus()).isEqualTo(expectedStatus);
            assertThat(updated.getAssessmentId()).isEqualTo(initial.getAssessmentId());
            assertThat(updated.getAppointmentId()).isEqualTo(initial.getAppointmentId());
            assertThat(updated.getAuditHistory()).hasSize(initialAuditSize + 1);
            assertThat(updated.getAuditHistory().getLast()).isEqualTo(
                    new TriageAuditEntry(operation.event, occurredAt, operation.reasonCode));
            if (expectedStatus == TriageAssessmentStatus.COMPLETED) {
                assertThat(updated.getResult()).contains(RESULT);
            } else {
                assertThat(updated.getResult()).isEmpty();
            }
        }
        assertThat(initial.getStatus()).isEqualTo(initialStatus);
        assertThat(initial.getAuditHistory()).hasSize(initialAuditSize);
    }

    @ParameterizedTest
    @CsvSource({
            "IN_PROGRESS, PENDING",
            "IN_PROGRESS, COMPLETE",
            "IN_PROGRESS, REFER",
            "PENDING_REVIEW, RETRY",
            "PENDING_REVIEW, REFER"
    })
    void rejectsBackwardTimestampsForEachAllowedTransition(
            TriageAssessmentStatus initialStatus, Operation operation) {
        TriageAssessment assessment = withStatus(initialStatus);
        Instant beforeLatestEvent = assessment.getAuditHistory().getLast().occurredAt().minusNanos(1);
        assertThatThrownBy(() -> operation.apply(assessment, beforeLatestEvent))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void retriesPreserveOrderedHistoryAndAllowEqualTimestamps() {
        TriageAssessment started = start();
        Instant reviewTime = STARTED_AT.plusSeconds(1);
        TriageAssessment pending = started.markPendingReview(TriageReasonCode.ASSESSMENT_UNAVAILABLE, reviewTime);
        TriageAssessment retried = pending.retry(reviewTime);
        TriageAssessment completed = retried.complete(RESULT, reviewTime.plusSeconds(1));

        assertThat(started.getAuditHistory()).hasSize(1);
        assertThat(pending.getAuditHistory()).hasSize(2);
        assertThat(pending.getResult()).isEmpty();
        assertThat(retried.getResult()).isEmpty();
        assertThat(completed.getAuditHistory()).containsExactly(
                new TriageAuditEntry(TriageAuditEvent.STARTED, STARTED_AT, null),
                new TriageAuditEntry(TriageAuditEvent.MARKED_PENDING_REVIEW, reviewTime,
                        TriageReasonCode.ASSESSMENT_UNAVAILABLE),
                new TriageAuditEntry(TriageAuditEvent.RETRIED, reviewTime, null),
                new TriageAuditEntry(TriageAuditEvent.COMPLETED, reviewTime.plusSeconds(1), null));
    }

    @Test
    void requiresOperationDetailsBeforeTransitioning() {
        TriageAssessment started = start();

        assertThatThrownBy(() -> started.complete(null, STARTED_AT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> started.markPendingReview(null, STARTED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> started.refer(null, STARTED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> started.complete(RESULT, null))
                .isInstanceOf(NullPointerException.class);
        assertThat(started.getStatus()).isEqualTo(TriageAssessmentStatus.IN_PROGRESS);
        assertThat(started.getAuditHistory()).hasSize(1);
    }

    private static TriageAssessment start() {
        return TriageAssessment.start("assessment", "appointment", STARTED_AT);
    }

    private static TriageAssessment withStatus(TriageAssessmentStatus status) {
        TriageAssessment started = start();
        Instant nextTime = STARTED_AT.plusSeconds(1);
        return switch (status) {
            case IN_PROGRESS -> started;
            case PENDING_REVIEW -> started.markPendingReview(TriageReasonCode.REVIEW_REQUIRED, nextTime);
            case COMPLETED -> started.complete(RESULT, nextTime);
            case REFERRED -> started.refer(TriageReasonCode.SAFETY_ESCALATION, nextTime);
        };
    }

    private enum Operation {
        PENDING(TriageAuditEvent.MARKED_PENDING_REVIEW, TriageReasonCode.REVIEW_REQUIRED),
        RETRY(TriageAuditEvent.RETRIED, null),
        COMPLETE(TriageAuditEvent.COMPLETED, null),
        REFER(TriageAuditEvent.REFERRED, TriageReasonCode.SAFETY_ESCALATION);

        private final TriageAuditEvent event;
        private final TriageReasonCode reasonCode;

        Operation(TriageAuditEvent event, TriageReasonCode reasonCode) {
            this.event = event;
            this.reasonCode = reasonCode;
        }

        private TriageAssessment apply(TriageAssessment assessment, Instant time) {
            return switch (this) {
                case PENDING -> assessment.markPendingReview(reasonCode, time);
                case RETRY -> assessment.retry(time);
                case COMPLETE -> assessment.complete(RESULT, time);
                case REFER -> assessment.refer(reasonCode, time);
            };
        }
    }
}
