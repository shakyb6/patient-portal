package com.patientportal.infrastructure.persistence.postgres.records.entity;

import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.domain.records.model.InsurancePolicy;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "insurance_policies", indexes = {@Index(name = "idx_insurance_patient", columnList = "patient_id"),
        @Index(name = "idx_insurance_pending", columnList = "status, submitted_at")})
public class InsurancePolicyJpaEntity {
    @Id
    private String insuranceId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false, updatable = false)
    private PatientJpaEntity patient;

    @Version
    private Long version;

    @Column(nullable = false, updatable = false, length = InsurancePolicy.INSURER_NAME_LIMIT)
    private String insurerName;

    @Column(nullable = false, updatable = false, length = InsurancePolicy.IDENTIFIER_LIMIT)
    private String memberNumber;

    @Column(updatable = false, length = InsurancePolicy.IDENTIFIER_LIMIT)
    private String groupNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InsurancePolicy.Status status;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column
    private String reviewedByStaffId;

    @Column
    private Instant reviewedAt;

    @Column(length = InsurancePolicy.REJECTION_REASON_LIMIT)
    private String rejectionReason;

    protected InsurancePolicyJpaEntity() {
    }

    public InsurancePolicyJpaEntity(
            String insuranceId, PatientJpaEntity patient,
            String insurerName, String memberNumber, String groupNumber, InsurancePolicy.Status status,
            Instant submittedAt, String reviewedByStaffId, Instant reviewedAt, String rejectionReason
    ) {
        this.insuranceId = insuranceId;
        this.patient = patient;
        this.insurerName = insurerName;
        this.memberNumber = memberNumber;
        this.groupNumber = groupNumber;
        this.status = status;
        this.submittedAt = submittedAt;
        this.reviewedByStaffId = reviewedByStaffId;
        this.reviewedAt = reviewedAt;
        this.rejectionReason = rejectionReason;
    }

    public String getPatientId() {
        return patient.getPatientId();
    }

    public String getInsuranceId() {
        return insuranceId;
    }

    public String getInsurerName() {
        return insurerName;
    }

    public String getMemberNumber() {
        return memberNumber;
    }

    public String getGroupNumber() {
        return groupNumber;
    }

    public InsurancePolicy.Status getStatus() {
        return status;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public String getReviewedByStaffId() {
        return reviewedByStaffId;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void recordDecision(InsurancePolicy reviewed) {
        status = reviewed.status();
        reviewedByStaffId = reviewed.reviewedByStaffId();
        reviewedAt = reviewed.reviewedAt();
        rejectionReason = reviewed.rejectionReason();
    }
}
