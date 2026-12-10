package com.patientportal.infrastructure.persistence.postgres.records.entity;

import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "lab_reports", indexes = @Index(name = "idx_lab_report_patient", columnList = "patient_id"))
public class LabReportJpaEntity {
    @Id
    private String reportId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false, updatable = false)
    private PatientJpaEntity patient;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String reference;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String title;

    @Column(nullable = false, updatable = false)
    private LocalDate reportedOn;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String resultText;

    protected LabReportJpaEntity() {
    }

    public LabReportJpaEntity(
            String reportId, PatientJpaEntity patient,
            String reference, String title, LocalDate reportedOn,
            String resultText
    ) {
        this.reportId = reportId;
        this.patient = patient;
        this.reference = reference;
        this.title = title;
        this.reportedOn = reportedOn;
        this.resultText = resultText;
    }

    public String getPatientId() {
        return patient.getPatientId();
    }

    public String getReportId() {
        return reportId;
    }

    public String getReference() {
        return reference;
    }

    public String getTitle() {
        return title;
    }

    public LocalDate getReportedOn() {
        return reportedOn;
    }

    public String getResultText() {
        return resultText;
    }
}
