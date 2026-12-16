package com.patientportal.domain.appointment.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public record AppointmentState(
        String appointmentId,
        String patientId,
        String requestReference,
        String appointmentNumber,
        AppointmentStatus status,
        AppointmentIntake intake,
        ClinicalContext clinicalContext,
        AppointmentPreferences preferences,
        ResourceRequirements resourceRequirements,
        TriageConsent triageConsent,
        AppointmentProposal proposal,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime submittedAt,
        LocalDateTime confirmedAt,
        List<ValidationError> validationErrors,
        String reservationId,
        String cancellationReason,
        LocalDateTime cancelledAt,
        String replacementAppointmentId,
        LocalDateTime rescheduledAt,
        LocalDateTime completedAt,
        LocalDateTime noShowMarkedAt,
        SafetyReferral safetyReferral
) {
    public AppointmentState {
        Objects.requireNonNull(status, "Appointment status is required");
        Objects.requireNonNull(updatedAt, "Appointment update time is required");
        validationErrors = List.copyOf(validationErrors);
        if (safetyReferral != null && status != AppointmentStatus.REFERRED_TO_CLINICAL_STAFF) {
            throw new IllegalArgumentException("A safety referral requires a referred appointment");
        }
    }
}
