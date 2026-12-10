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

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "bills", indexes = @Index(name = "idx_bill_patient", columnList = "patient_id"))
public class BillJpaEntity {
    @Id
    private String billId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false, updatable = false)
    private PatientJpaEntity patient;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String reference;

    @Column(nullable = false, updatable = false)
    private LocalDate issuedOn;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String description;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal amountDue;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    protected BillJpaEntity() {
    }

    public BillJpaEntity(
            String billId, PatientJpaEntity patient,
            String reference, LocalDate issuedOn, String description,
            BigDecimal amountDue, String currency
    ) {
        this.billId = billId;
        this.patient = patient;
        this.reference = reference;
        this.issuedOn = issuedOn;
        this.description = description;
        this.amountDue = amountDue;
        this.currency = currency;
    }

    public String getPatientId() {
        return patient.getPatientId();
    }

    public String getBillId() {
        return billId;
    }

    public String getReference() {
        return reference;
    }

    public LocalDate getIssuedOn() {
        return issuedOn;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getAmountDue() {
        return amountDue;
    }

    public String getCurrency() {
        return currency;
    }
}
