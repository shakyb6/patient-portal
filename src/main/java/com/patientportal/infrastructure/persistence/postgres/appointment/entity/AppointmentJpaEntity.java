package com.patientportal.infrastructure.persistence.postgres.appointment.entity;

import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.ResourceType;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "appointments", indexes = @Index(name = "idx_appointments_patient_id", columnList = "patient_id"))
public class AppointmentJpaEntity {
    @Id
    @Column(name = "appointment_id")
    private String appointmentId;

    @Version
    private Long version;

    @Column(name = "patient_id", nullable = false, updatable = false)
    private String patientId;

    @Column(name = "request_reference", unique = true, columnDefinition = "text")
    private String requestReference;

    @Column(name = "appointment_number", unique = true, columnDefinition = "text")
    private String appointmentNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AppointmentStatus status;

    @Embedded
    @AttributeOverride(name = "present", column = @Column(name = "intake_present"))
    private AppointmentJpaValues.Intake intake;

    @Embedded
    private AppointmentJpaValues.Clinical clinicalContext;

    @Embedded
    @AttributeOverride(name = "present", column = @Column(name = "preferences_present"))
    private AppointmentJpaValues.Preferences preferences;

    @Embedded
    private AppointmentJpaValues.Resources resourceRequirements;

    @Embedded
    @AttributeOverride(name = "present", column = @Column(name = "consent_present"))
    private AppointmentJpaValues.Consent triageConsent;

    @Embedded
    private AppointmentJpaValues.Proposal proposal;

    @Embedded
    private SafetyReferralEmbeddable safetyReferral;

    public SafetyReferralEmbeddable getSafetyReferral() {
        return safetyReferral;
    }

    public void setSafetyReferral(SafetyReferralEmbeddable safetyReferral) {
        this.safetyReferral = safetyReferral;
    }

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "created_at", nullable = false)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "created_at_extra_nanos", nullable = false))
    })
    private AppointmentJpaValues.PreciseTimestamp createdAt;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "updated_at", nullable = false)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "updated_at_extra_nanos", nullable = false))
    })
    private AppointmentJpaValues.PreciseTimestamp updatedAt;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "submitted_at", precision = 6)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "submitted_at_extra_nanos"))
    })
    private AppointmentJpaValues.PreciseTimestamp submittedAt;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "confirmed_at", precision = 6)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "confirmed_at_extra_nanos"))
    })
    private AppointmentJpaValues.PreciseTimestamp confirmedAt;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "cancelled_at", precision = 6)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "cancelled_at_extra_nanos"))
    })
    private AppointmentJpaValues.PreciseTimestamp cancelledAt;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "rescheduled_at", precision = 6)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "rescheduled_at_extra_nanos"))
    })
    private AppointmentJpaValues.PreciseTimestamp rescheduledAt;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "completed_at", precision = 6)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "completed_at_extra_nanos"))
    })
    private AppointmentJpaValues.PreciseTimestamp completedAt;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "no_show_marked_at", precision = 6)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "no_show_marked_at_extra_nanos"))
    })
    private AppointmentJpaValues.PreciseTimestamp noShowMarkedAt;

    @Column(columnDefinition = "text")
    private String reservationId;

    @Column(columnDefinition = "text")
    private String cancellationReason;

    @Column(columnDefinition = "text")
    private String replacementAppointmentId;

    @ElementCollection
    @CollectionTable(name = "appointment_chronic_conditions", joinColumns = @JoinColumn(name = "appointment_id"))
    @OrderColumn(name = "list_position")
    @Column(name = "condition_name", nullable = false, columnDefinition = "text")
    private List<String> chronicConditions = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "appointment_medications", joinColumns = @JoinColumn(name = "appointment_id"))
    @OrderColumn(name = "list_position")
    @Column(name = "medication", nullable = false, columnDefinition = "text")
    private List<String> currentMedications = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "appointment_allergies", joinColumns = @JoinColumn(name = "appointment_id"))
    @OrderColumn(name = "list_position")
    @Column(name = "allergy", nullable = false, columnDefinition = "text")
    private List<String> allergies = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "appointment_validation_errors", joinColumns = @JoinColumn(name = "appointment_id"))
    @OrderColumn(name = "list_position")
    private List<AppointmentJpaValues.Error> validationErrors = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "appointment_required_resources", joinColumns = @JoinColumn(name = "appointment_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false)
    private Set<ResourceType> requiredResources = new HashSet<>();

    protected AppointmentJpaEntity() {
    }

    public AppointmentJpaEntity(String appointmentId, String patientId) {
        this.appointmentId = appointmentId;
        this.patientId = patientId;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getRequestReference() {
        return requestReference;
    }

    public void setRequestReference(String requestReference) {
        this.requestReference = requestReference;
    }

    public String getAppointmentNumber() {
        return appointmentNumber;
    }

    public void setAppointmentNumber(String appointmentNumber) {
        this.appointmentNumber = appointmentNumber;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }

    public AppointmentJpaValues.Intake getIntake() {
        return intake;
    }

    public void setIntake(AppointmentJpaValues.Intake intake) {
        this.intake = intake;
    }

    public AppointmentJpaValues.Clinical getClinicalContext() {
        return clinicalContext;
    }

    public void setClinicalContext(AppointmentJpaValues.Clinical clinicalContext) {
        this.clinicalContext = clinicalContext;
    }

    public AppointmentJpaValues.Preferences getPreferences() {
        return preferences;
    }

    public void setPreferences(AppointmentJpaValues.Preferences preferences) {
        this.preferences = preferences;
    }

    public AppointmentJpaValues.Resources getResourceRequirements() {
        return resourceRequirements;
    }

    public void setResourceRequirements(AppointmentJpaValues.Resources resourceRequirements) {
        this.resourceRequirements = resourceRequirements;
    }

    public AppointmentJpaValues.Consent getTriageConsent() {
        return triageConsent;
    }

    public void setTriageConsent(AppointmentJpaValues.Consent triageConsent) {
        this.triageConsent = triageConsent;
    }

    public AppointmentJpaValues.Proposal getProposal() {
        return proposal;
    }

    public void setProposal(AppointmentJpaValues.Proposal proposal) {
        this.proposal = proposal;
    }

    public AppointmentJpaValues.PreciseTimestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(AppointmentJpaValues.PreciseTimestamp createdAt) {
        this.createdAt = createdAt;
    }

    public AppointmentJpaValues.PreciseTimestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(AppointmentJpaValues.PreciseTimestamp updatedAt) {
        this.updatedAt = updatedAt;
    }

    public AppointmentJpaValues.PreciseTimestamp getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(AppointmentJpaValues.PreciseTimestamp submittedAt) {
        this.submittedAt = submittedAt;
    }

    public AppointmentJpaValues.PreciseTimestamp getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(AppointmentJpaValues.PreciseTimestamp confirmedAt) {
        this.confirmedAt = confirmedAt;
    }

    public AppointmentJpaValues.PreciseTimestamp getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(AppointmentJpaValues.PreciseTimestamp cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public AppointmentJpaValues.PreciseTimestamp getRescheduledAt() {
        return rescheduledAt;
    }

    public void setRescheduledAt(AppointmentJpaValues.PreciseTimestamp rescheduledAt) {
        this.rescheduledAt = rescheduledAt;
    }

    public AppointmentJpaValues.PreciseTimestamp getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(AppointmentJpaValues.PreciseTimestamp completedAt) {
        this.completedAt = completedAt;
    }

    public AppointmentJpaValues.PreciseTimestamp getNoShowMarkedAt() {
        return noShowMarkedAt;
    }

    public void setNoShowMarkedAt(AppointmentJpaValues.PreciseTimestamp noShowMarkedAt) {
        this.noShowMarkedAt = noShowMarkedAt;
    }

    public String getReservationId() {
        return reservationId;
    }

    public void setReservationId(String reservationId) {
        this.reservationId = reservationId;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public String getReplacementAppointmentId() {
        return replacementAppointmentId;
    }

    public void setReplacementAppointmentId(String replacementAppointmentId) {
        this.replacementAppointmentId = replacementAppointmentId;
    }

    public List<String> getChronicConditions() {
        return chronicConditions;
    }

    public List<String> getCurrentMedications() {
        return currentMedications;
    }

    public List<String> getAllergies() {
        return allergies;
    }

    public List<AppointmentJpaValues.Error> getValidationErrors() {
        return validationErrors;
    }

    public Set<ResourceType> getRequiredResources() {
        return requiredResources;
    }
}
