package com.patientportal.domain.triage.model;

import java.time.Instant;
import java.util.Objects;

public record TriageAuditEntry(TriageAuditEvent event, Instant occurredAt, TriageReasonCode reasonCode) {
    public TriageAuditEntry {
        Objects.requireNonNull(event, "Audit event is required");
        Objects.requireNonNull(occurredAt, "Audit timestamp is required");
        boolean requiresReason = event == TriageAuditEvent.MARKED_PENDING_REVIEW || event == TriageAuditEvent.REFERRED;
        if (requiresReason && reasonCode == null) {
            throw new IllegalArgumentException("A reason code is required for " + event);
        }
        if (!requiresReason && reasonCode != null) {
            throw new IllegalArgumentException("A reason code is only allowed for pending review or referral");
        }
    }
}
