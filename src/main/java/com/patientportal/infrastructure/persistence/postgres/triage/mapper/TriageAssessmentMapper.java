package com.patientportal.infrastructure.persistence.postgres.triage.mapper;

import com.patientportal.domain.triage.model.TriageAssessment;
import com.patientportal.domain.triage.model.TriageAuditEntry;
import com.patientportal.domain.triage.model.TriageResult;
import com.patientportal.domain.triage.model.UrgencyScore;
import com.patientportal.infrastructure.persistence.postgres.triage.entity.TriageAssessmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.triage.entity.TriageAuditEntryEmbeddable;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
public class TriageAssessmentMapper {
    public TriageAssessment toDomain(TriageAssessmentJpaEntity entity) {
        Integer score = entity.getUrgencyScore();
        TriageResult result = score == null ? null : new TriageResult(new UrgencyScore(score));
        List<TriageAuditEntry> history = entity.getAuditHistory().stream()
                .map(entry -> new TriageAuditEntry(
                        entry.event(), entry.occurredAt().plusNanos(entry.extraNanos()), entry.reasonCode()))
                .toList();
        return TriageAssessment.restore(
                entity.getAssessmentId(), entity.getAppointmentId(), entity.getStatus(), result, history);
    }

    public void updateEntity(TriageAssessment assessment, TriageAssessmentJpaEntity entity) {
        Integer score = assessment.getResult().map(result -> result.urgencyScore().value()).orElse(null);
        List<TriageAuditEntryEmbeddable> history = assessment.getAuditHistory().stream()
                .map(TriageAssessmentMapper::toEmbeddable)
                .toList();
        entity.update(assessment.getStatus(), score, history);
    }

    private static TriageAuditEntryEmbeddable toEmbeddable(TriageAuditEntry entry) {
        Instant time = entry.occurredAt();
        // PostgreSQL timestamps have microsecond precision. Store the remaining nanoseconds separately.
        return new TriageAuditEntryEmbeddable(
                entry.event(), time.truncatedTo(ChronoUnit.MICROS), time.getNano() % 1_000, entry.reasonCode());
    }
}
