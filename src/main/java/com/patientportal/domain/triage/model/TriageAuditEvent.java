package com.patientportal.domain.triage.model;

public enum TriageAuditEvent {
    STARTED,
    MARKED_PENDING_REVIEW,
    RETRIED,
    COMPLETED,
    REFERRED
}
