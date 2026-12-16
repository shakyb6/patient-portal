package com.patientportal.presentation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.presentation.dto.AppointmentDraftFields;

import java.time.LocalDateTime;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;

public record AppointmentResponse(
        String appointmentId,
        AppointmentStatus status,
        String requestReference,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime submittedAt,
        boolean canDeleteDraft,
        AppointmentDraftFields.Intake intake,
        AppointmentDraftFields.Clinical clinicalContext,
        AppointmentDraftFields.Preferences preferences,
        AppointmentDraftFields.Resources resourceRequirements,
        AppointmentDraftFields.Consent triageConsent,
        List<FieldError> validationErrors,
        @JsonInclude(JsonInclude.Include.NON_NULL) PatientProposal proposal,
        @JsonInclude(JsonInclude.Include.NON_NULL) ConfirmedBooking booking,
        @JsonInclude(JsonInclude.Include.NON_NULL) Lifecycle lifecycle,
        @JsonInclude(JsonInclude.Include.NON_NULL) String originalAppointmentId,
        @JsonInclude(JsonInclude.Include.NON_NULL) EmergencyGuidance emergencyGuidance
) {
    public static AppointmentResponse from(Appointment appointment) {
        return from(appointment, null);
    }

    public static AppointmentResponse from(Appointment appointment, String originalAppointmentId) {
        return from(appointment, originalAppointmentId, PatientProposal::from);
    }

    public static AppointmentResponse from(Appointment appointment, String originalAppointmentId,
                                           Function<AppointmentProposal, PatientProposal> slotMapper) {
        AppointmentDraftFields draft = AppointmentDraftFields.from(appointment);
        List<FieldError> errors = fieldErrors(appointment);
        boolean proposalVisible = appointment.getStatus() == AppointmentStatus.AWAITING_PATIENT_RESPONSE;
        boolean booked = appointment.getConfirmedAt() != null;
        PatientProposal slot = proposalVisible || booked ? slotMapper.apply(appointment.getProposal()) : null;
        return new AppointmentResponse(
                appointment.getAppointmentId(), appointment.getStatus(), appointment.getRequestReference(),
                appointment.getCreatedAt(), appointment.getUpdatedAt(), appointment.getSubmittedAt(), appointment.canDeleteDraft(),
                draft.intake(), draft.clinicalContext(), draft.preferences(), draft.resourceRequirements(),
                draft.triageConsent(), errors, proposalVisible ? slot : null,
                booked ? new ConfirmedBooking(appointment.getAppointmentNumber(), appointment.getConfirmedAt(), slot) : null,
                Lifecycle.from(appointment), originalAppointmentId,
                appointment.getSafetyReferral() == null ? null : new EmergencyGuidance(
                        "Seek emergency medical assistance now. Do not wait for an appointment or a staff response."));
    }

    public record EmergencyGuidance(String message) {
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
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PatientProposal(
            LocalDateTime startTime, LocalDateTime endTime, String facilityId, String doctorId, String nurseId,
            String facilityName, String doctorName, String nurseName, String roomName, Instant holdExpiresAt
    ) {
        static PatientProposal from(AppointmentProposal proposal) {
            if (proposal == null) {
                return null;
            }
            return new PatientProposal(proposal.timeSlot().startTime(), proposal.timeSlot().endTime(),
                    proposal.facilityId(), proposal.doctorId(), proposal.nurseId(), null, null, null, null,
                    proposal.holdExpiresAt());
        }
    }

    public record FieldError(String field, String message) {
    }
}
