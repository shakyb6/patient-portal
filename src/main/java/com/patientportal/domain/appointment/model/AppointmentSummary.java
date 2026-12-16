package com.patientportal.domain.appointment.model;

import java.time.LocalDateTime;

public record AppointmentSummary(
        String appointmentId, String patientId, String requestReference, String appointmentNumber, VisitType visitType,
        AppointmentStatus status, LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime submittedAt,
        LocalDateTime confirmedAt, AppointmentProposal proposal
) {
    public static AppointmentSummary from(Appointment appointment) {
        AppointmentIntake intake = appointment.getIntake();
        return new AppointmentSummary(appointment.getAppointmentId(), appointment.getPatientId(), appointment.getRequestReference(),
                appointment.getAppointmentNumber(), intake == null ? null : intake.visitType(), appointment.getStatus(),
                appointment.getCreatedAt(), appointment.getUpdatedAt(), appointment.getSubmittedAt(),
                appointment.getConfirmedAt(), appointment.getProposal());
    }
}
