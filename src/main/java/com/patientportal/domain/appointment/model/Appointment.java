package com.patientportal.domain.appointment.model;

import java.time.LocalDateTime;

public class Appointment {

    private final String appointmentId;
    private final String patientId;

    private String requestReference;
    private String appointmentNumber;

    private AppointmentStatus status;

    private AppointmentIntake intake;
    private ClinicalContext clinicalContext;
    private AppointmentPreferences preferences;
    private ResourceRequirements resourceRequirements;
    private TriageConsent triageConsent;

    private AppointmentProposal proposal;

    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime submittedAt;
    private LocalDateTime confirmedAt;

    private Appointment(
            String appointmentId,
            String patientId,
            LocalDateTime currentTime
    ) {

        if (appointmentId == null || appointmentId.isBlank()) {
            throw new IllegalArgumentException(
                    "Appointment ID is required"
            );
        }

        if (patientId == null || patientId.isBlank()) {
            throw new IllegalArgumentException(
                    "Patient ID is required"
            );
        }

        if (currentTime == null) {
            throw new IllegalArgumentException(
                    "Creation time is required"
            );
        }

        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.status = AppointmentStatus.DRAFT;
        this.createdAt = currentTime;
        this.updatedAt = currentTime;
    }

    public static Appointment createDraft(
            String appointmentId,
            String patientId,
            LocalDateTime currentTime
    ) {
        return new Appointment(
                appointmentId,
                patientId,
                currentTime
        );
    }

    public void updateDraft(
            AppointmentIntake intake,
            ClinicalContext clinicalContext,
            AppointmentPreferences preferences,
            ResourceRequirements resourceRequirements,
            TriageConsent triageConsent,
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.DRAFT);

        ensureValidUpdateTime(currentTime);

        this.intake = intake;
        this.clinicalContext = clinicalContext;
        this.preferences = preferences;
        this.resourceRequirements = resourceRequirements;
        this.triageConsent = triageConsent;
        this.updatedAt = currentTime;
    }

    private void ensureStatus(AppointmentStatus expectedStatus) {

        if (this.status != expectedStatus) {
            throw new IllegalStateException(
                    "Expected status: " + expectedStatus
                            + ", but current status is: " + status
            );
        }
    }

    public void submit(
            String requestReference,
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.DRAFT);

        if (requestReference == null
                || requestReference.isBlank()) {

            throw new IllegalArgumentException(
                    "Request reference is required"
            );
        }

        ensureValidUpdateTime(currentTime);

        this.requestReference = requestReference;
        this.submittedAt = currentTime;
        this.updatedAt = currentTime;
        this.status = AppointmentStatus.SUBMITTED;
    }

    private void ensureValidUpdateTime(
            LocalDateTime currentTime
    ) {

        if (currentTime == null
                || currentTime.isBefore(updatedAt)) {

            throw new IllegalArgumentException(
                    "Invalid update time"
            );
        }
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

    public String getAppointmentNumber() {
        return appointmentNumber;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public AppointmentIntake getIntake() {
        return intake;
    }

    public ClinicalContext getClinicalContext() {
        return clinicalContext;
    }

    public AppointmentPreferences getPreferences() {
        return preferences;
    }

    public ResourceRequirements getResourceRequirements() {
        return resourceRequirements;
    }

    public TriageConsent getTriageConsent() {
        return triageConsent;
    }

    public AppointmentProposal getProposal() {
        return proposal;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }


}