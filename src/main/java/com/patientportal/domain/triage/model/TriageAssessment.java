package com.patientportal.domain.triage.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class TriageAssessment {
    private final String assessmentId;
    private final String appointmentId;
    private final TriageAssessmentStatus status;
    private final TriageResult result;
    private final List<TriageAuditEntry> auditHistory;

    private TriageAssessment(
            String assessmentId,
            String appointmentId,
            TriageAssessmentStatus status,
            TriageResult result,
            List<TriageAuditEntry> auditHistory
    ) {
        this.assessmentId = assessmentId;
        this.appointmentId = appointmentId;
        this.status = status;
        this.result = result;
        this.auditHistory = List.copyOf(auditHistory);
    }

    public static TriageAssessment start(String assessmentId, String appointmentId, Instant occurredAt) {
        TriageAuditEntry entry = new TriageAuditEntry(TriageAuditEvent.STARTED, occurredAt, null);
        return restore(assessmentId, appointmentId, TriageAssessmentStatus.IN_PROGRESS, null, List.of(entry));
    }

    public static TriageAssessment restore(
            String assessmentId, String appointmentId, TriageAssessmentStatus status,
            TriageResult result, List<TriageAuditEntry> auditHistory) {
        if (assessmentId == null || assessmentId.isBlank()) {
            throw new IllegalArgumentException("Assessment ID is required");
        }
        if (appointmentId == null || appointmentId.isBlank()) {
            throw new IllegalArgumentException("Appointment ID is required");
        }
        Objects.requireNonNull(status, "Assessment status is required");
        if ((status == TriageAssessmentStatus.COMPLETED) != (result != null)) {
            throw new IllegalArgumentException("Only a completed assessment has a result");
        }

        List<TriageAuditEntry> history = List.copyOf(auditHistory);
        if (history.isEmpty() || history.getFirst().event() != TriageAuditEvent.STARTED) {
            throw new IllegalArgumentException("Audit history must begin with a start event");
        }
        TriageAssessmentStatus recordedStatus = TriageAssessmentStatus.IN_PROGRESS;
        Instant lastTime = history.getFirst().occurredAt();
        for (TriageAuditEntry entry : history.subList(1, history.size())) {
            if (entry.occurredAt().isBefore(lastTime)) {
                throw new IllegalArgumentException("Audit timestamps cannot move backward");
            }
            recordedStatus = statusAfter(recordedStatus, entry.event());
            lastTime = entry.occurredAt();
        }
        if (status != recordedStatus) {
            throw new IllegalArgumentException("Assessment status must match its audit history");
        }
        return new TriageAssessment(assessmentId, appointmentId, status, result, history);
    }

    private static TriageAssessmentStatus statusAfter(TriageAssessmentStatus current, TriageAuditEvent event) {
        TriageAssessmentStatus next = switch (event) {
            case STARTED -> null;
            case MARKED_PENDING_REVIEW -> current == TriageAssessmentStatus.IN_PROGRESS
                    ? TriageAssessmentStatus.PENDING_REVIEW : null;
            case RETRIED -> current == TriageAssessmentStatus.PENDING_REVIEW
                    ? TriageAssessmentStatus.IN_PROGRESS : null;
            case COMPLETED -> current == TriageAssessmentStatus.IN_PROGRESS
                    ? TriageAssessmentStatus.COMPLETED : null;
            case REFERRED -> current == TriageAssessmentStatus.IN_PROGRESS
                    || current == TriageAssessmentStatus.PENDING_REVIEW ? TriageAssessmentStatus.REFERRED : null;
        };
        if (next == null) {
            throw new IllegalArgumentException("Invalid audit event " + event + " for status " + current);
        }
        return next;
    }

    public TriageAssessment markPendingReview(TriageReasonCode reasonCode, Instant occurredAt) {
        requireStatus(TriageAssessmentStatus.IN_PROGRESS);
        return transition(TriageAssessmentStatus.PENDING_REVIEW, null,
                new TriageAuditEntry(TriageAuditEvent.MARKED_PENDING_REVIEW, occurredAt, reasonCode));
    }

    public TriageAssessment retry(Instant occurredAt) {
        requireStatus(TriageAssessmentStatus.PENDING_REVIEW);
        return transition(TriageAssessmentStatus.IN_PROGRESS, null,
                new TriageAuditEntry(TriageAuditEvent.RETRIED, occurredAt, null));
    }

    public TriageAssessment complete(TriageResult result, Instant occurredAt) {
        requireStatus(TriageAssessmentStatus.IN_PROGRESS);
        Objects.requireNonNull(result, "Triage result is required");
        return transition(TriageAssessmentStatus.COMPLETED, result,
                new TriageAuditEntry(TriageAuditEvent.COMPLETED, occurredAt, null));
    }

    public TriageAssessment refer(TriageReasonCode reasonCode, Instant occurredAt) {
        if (status != TriageAssessmentStatus.IN_PROGRESS && status != TriageAssessmentStatus.PENDING_REVIEW) {
            throw new IllegalStateException("Cannot refer a triage assessment in status " + status);
        }
        return transition(TriageAssessmentStatus.REFERRED, null,
                new TriageAuditEntry(TriageAuditEvent.REFERRED, occurredAt, reasonCode));
    }

    private void requireStatus(TriageAssessmentStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Expected triage status " + expected + ", but was " + status);
        }
    }

    private TriageAssessment transition(
            TriageAssessmentStatus nextStatus, TriageResult nextResult, TriageAuditEntry entry) {
        if (entry.occurredAt().isBefore(auditHistory.getLast().occurredAt())) {
            throw new IllegalArgumentException("Audit timestamp cannot precede the latest assessment event");
        }

        List<TriageAuditEntry> updatedHistory = new ArrayList<>(auditHistory);
        updatedHistory.add(entry);
        return new TriageAssessment(assessmentId, appointmentId, nextStatus, nextResult, updatedHistory);
    }

    public String getAssessmentId() {
        return assessmentId;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public TriageAssessmentStatus getStatus() {
        return status;
    }

    public Optional<TriageResult> getResult() {
        return Optional.ofNullable(result);
    }

    public List<TriageAuditEntry> getAuditHistory() {
        return auditHistory;
    }
}
