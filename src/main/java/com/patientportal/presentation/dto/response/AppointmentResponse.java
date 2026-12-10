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
        @JsonInclude(JsonInclude.Include.NON_NULL) PatientProposal proposal
) {
    public static AppointmentResponse from(Appointment appointment) {
        AppointmentDraftFields draft = AppointmentDraftFields.from(appointment);
        List<FieldError> errors = appointment.getValidationErrors().stream()
                .map(error -> new FieldError(error.field(), error.message()))
                .toList();
        return new AppointmentResponse(
                appointment.getAppointmentId(), appointment.getStatus(), appointment.getRequestReference(),
                appointment.getCreatedAt(), appointment.getUpdatedAt(), appointment.getSubmittedAt(),
                draft.intake(), draft.clinicalContext(), draft.preferences(), draft.resourceRequirements(),
                draft.triageConsent(), errors, appointment.getStatus() == AppointmentStatus.AWAITING_PATIENT_RESPONSE
                        ? PatientProposal.from(appointment.getProposal()) : null);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PatientProposal(
            LocalDateTime startTime, LocalDateTime endTime, String facilityId, String doctorId, String nurseId
    ) {
        private static PatientProposal from(AppointmentProposal proposal) {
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
