package com.patientportal.presentation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.presentation.dto.AppointmentDraftFields;

import java.time.LocalDateTime;
import java.util.List;

public record AppointmentResponse(
        String appointmentId,
        AppointmentStatus status,
        String requestReference,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime submittedAt,
        AppointmentDraftFields.Intake intake,
        AppointmentDraftFields.Clinical clinicalContext,
        AppointmentDraftFields.Preferences preferences,
        AppointmentDraftFields.Resources resourceRequirements,
        AppointmentDraftFields.Consent triageConsent,
        List<FieldError> validationErrors,
        @JsonInclude(JsonInclude.Include.NON_NULL) PatientProposal proposal,
        @JsonInclude(JsonInclude.Include.NON_NULL) ConfirmedBooking booking,
        @JsonInclude(JsonInclude.Include.NON_NULL) Lifecycle lifecycle,
        @JsonInclude(JsonInclude.Include.NON_NULL) String originalAppointmentId
) {
    public static AppointmentResponse from(Appointment appointment) {
        return from(appointment, null);
    }

    public static AppointmentResponse from(Appointment appointment, String originalAppointmentId) {
        AppointmentDraftFields draft = AppointmentDraftFields.from(appointment);
        List<FieldError> errors = fieldErrors(appointment);
        return new AppointmentResponse(
                appointment.getAppointmentId(), appointment.getStatus(), appointment.getRequestReference(),
                appointment.getCreatedAt(), appointment.getUpdatedAt(), appointment.getSubmittedAt(),
                draft.intake(), draft.clinicalContext(), draft.preferences(), draft.resourceRequirements(),
                draft.triageConsent(), errors, appointment.getStatus() == AppointmentStatus.AWAITING_PATIENT_RESPONSE
                        ? PatientProposal.from(appointment.getProposal()) : null,
                appointment.getConfirmedAt() != null ? ConfirmedBooking.from(appointment) : null,
                Lifecycle.from(appointment), originalAppointmentId);
    }

    static List<FieldError> fieldErrors(Appointment appointment) {
        return appointment.getValidationErrors().stream()
                .map(error -> new FieldError(error.field(), error.message()))
                .toList();
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Lifecycle(
            String cancellationReason, LocalDateTime cancelledAt, String replacementAppointmentId,
            LocalDateTime rescheduledAt, LocalDateTime completedAt, LocalDateTime noShowMarkedAt
    ) {
        static Lifecycle from(Appointment appointment) {
            return switch (appointment.getStatus()) {
                case CANCELLED, RESCHEDULED, COMPLETED, NO_SHOW -> new Lifecycle(
                        appointment.getCancellationReason(), appointment.getCancelledAt(),
                        appointment.getReplacementAppointmentId(), appointment.getRescheduledAt(),
                        appointment.getCompletedAt(), appointment.getNoShowMarkedAt());
                default -> null;
            };
        }
    }

    public record ConfirmedBooking(String appointmentNumber, LocalDateTime confirmedAt, PatientProposal slot) {
        private static ConfirmedBooking from(Appointment appointment) {
            return new ConfirmedBooking(appointment.getAppointmentNumber(), appointment.getConfirmedAt(),
                    PatientProposal.from(appointment.getProposal()));
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PatientProposal(
            LocalDateTime startTime, LocalDateTime endTime, String facilityId, String doctorId, String nurseId
    ) {
        static PatientProposal from(AppointmentProposal proposal) {
            if (proposal == null) {
                return null;
            }
            return new PatientProposal(proposal.timeSlot().startTime(), proposal.timeSlot().endTime(),
                    proposal.facilityId(), proposal.doctorId(), proposal.nurseId());
        }
    }

    public record FieldError(String field, String message) {
    }
}
