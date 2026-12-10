package com.patientportal.presentation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.AppointmentSummary;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.presentation.dto.response.AppointmentResponse.ConfirmedBooking;
import com.patientportal.presentation.dto.response.AppointmentResponse.PatientProposal;

import java.time.LocalDateTime;

public record AppointmentSummaryResponse(
        String appointmentId, String requestReference, VisitType visitType, AppointmentStatus status,
        LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime submittedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) PatientProposal proposal,
        @JsonInclude(JsonInclude.Include.NON_NULL) ConfirmedBooking booking
) {
    public static AppointmentSummaryResponse from(AppointmentSummary summary) {
        PatientProposal slot = PatientProposal.from(summary.proposal());
        return new AppointmentSummaryResponse(summary.appointmentId(), summary.requestReference(), summary.visitType(),
                summary.status(), summary.createdAt(), summary.updatedAt(), summary.submittedAt(),
                summary.status() == AppointmentStatus.AWAITING_PATIENT_RESPONSE ? slot : null,
                summary.confirmedAt() == null ? null
                        : new ConfirmedBooking(summary.appointmentNumber(), summary.confirmedAt(), slot));
    }
}
