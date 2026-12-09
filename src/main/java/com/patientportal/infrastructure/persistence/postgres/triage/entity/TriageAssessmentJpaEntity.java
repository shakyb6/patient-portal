package com.patientportal.infrastructure.persistence.postgres.triage.entity;

import com.patientportal.domain.triage.model.TriageAssessmentStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "triage_assessments", indexes = @Index(
        name = "idx_triage_assessments_appointment_id", columnList = "appointment_id"))
public class TriageAssessmentJpaEntity {
    @Id
    @Column(name = "assessment_id")
    private String assessmentId;

    @Version
    private Long version;

    @Column(name = "appointment_id", nullable = false, updatable = false)
    private String appointmentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TriageAssessmentStatus status;

    @Column(name = "urgency_score")
    private Integer urgencyScore;

    @ElementCollection
    @CollectionTable(name = "triage_assessment_audit_entries", joinColumns = @JoinColumn(name = "assessment_id"))
    @OrderColumn(name = "audit_position")
    private List<TriageAuditEntryEmbeddable> auditHistory = new ArrayList<>();

    protected TriageAssessmentJpaEntity() {
    }

    public TriageAssessmentJpaEntity(String assessmentId, String appointmentId) {
        this.assessmentId = assessmentId;
        this.appointmentId = appointmentId;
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

    public Integer getUrgencyScore() {
        return urgencyScore;
    }

    public List<TriageAuditEntryEmbeddable> getAuditHistory() {
        return auditHistory;
    }

    public void update(TriageAssessmentStatus status, Integer urgencyScore, List<TriageAuditEntryEmbeddable> history) {
        int existingCount = auditHistory.size();
        if (history.size() < existingCount || !auditHistory.equals(history.subList(0, existingCount))) {
            throw new IllegalArgumentException("Triage assessment audit history can only be appended");
        }
        if (this.status != null && history.size() == existingCount
                && (this.status != status || !Objects.equals(this.urgencyScore, urgencyScore))) {
            throw new IllegalArgumentException("Triage assessment changes require a new audit entry");
        }

        this.status = status;
        this.urgencyScore = urgencyScore;
        if (history.size() > existingCount) {
            auditHistory.addAll(history.subList(existingCount, history.size()));
        }
    }
}
