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
        if (assessmentId == null || assessmentId.isBlank()) {
            throw new IllegalArgumentException("Assessment ID is required");
        }
        if (appointmentId == null || appointmentId.isBlank()) {
            throw new IllegalArgumentException("Appointment ID is required");
        }
        TriageAuditEntry entry = new TriageAuditEntry(TriageAuditEvent.STARTED, occurredAt, null);
        return new TriageAssessment(
                assessmentId, appointmentId, TriageAssessmentStatus.IN_PROGRESS, null, List.of(entry));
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
