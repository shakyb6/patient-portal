package com.patientportal.infrastructure.persistence.postgres.triage.entity;

import com.patientportal.domain.triage.model.TriageAuditEvent;
import com.patientportal.domain.triage.model.TriageReasonCode;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.Instant;

@Embeddable
public record TriageAuditEntryEmbeddable(
        @Enumerated(EnumType.STRING) @Column(nullable = false) TriageAuditEvent event,
        @Column(name = "occurred_at", nullable = false) Instant occurredAt,
        @Column(name = "occurred_at_extra_nanos", nullable = false) int extraNanos,
        @Enumerated(EnumType.STRING) @Column(name = "reason_code") TriageReasonCode reasonCode
) {
}
