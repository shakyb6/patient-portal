package com.patientportal.presentation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentSummary;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.presentation.dto.response.AppointmentResponse.ConfirmedBooking;
import com.patientportal.presentation.dto.response.AppointmentResponse.PatientProposal;

import java.time.LocalDateTime;
import java.util.function.Function;

public record AppointmentSummaryResponse(
        String appointmentId, String requestReference, VisitType visitType, AppointmentStatus status,
        LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime submittedAt,
        boolean canDeleteDraft,
        @JsonInclude(JsonInclude.Include.NON_NULL) PatientProposal proposal,
        @JsonInclude(JsonInclude.Include.NON_NULL) ConfirmedBooking booking,
        @JsonInclude(JsonInclude.Include.NON_NULL) String patientId,
        @JsonInclude(JsonInclude.Include.NON_NULL) String patientName
) {
    public static AppointmentSummaryResponse from(AppointmentSummary summary) {
        return from(summary, PatientProposal::from);
    }

    public static AppointmentSummaryResponse from(AppointmentSummary summary,
                                                  Function<AppointmentProposal, PatientProposal> slotMapper) {
        return from(summary, slotMapper, null, null);
    }

    static AppointmentSummaryResponse forStaff(AppointmentSummary summary,
                                                Function<AppointmentProposal, PatientProposal> slotMapper,
                                                String patientName) {
        return from(summary, slotMapper, summary.patientId(), patientName);
    }

    private static AppointmentSummaryResponse from(AppointmentSummary summary,
                                                   Function<AppointmentProposal, PatientProposal> slotMapper,
                                                   String patientId, String patientName) {
        boolean proposalVisible = summary.status() == AppointmentStatus.AWAITING_PATIENT_RESPONSE;
        boolean booked = summary.confirmedAt() != null;
        PatientProposal slot = proposalVisible || booked ? slotMapper.apply(summary.proposal()) : null;
        return new AppointmentSummaryResponse(summary.appointmentId(), summary.requestReference(), summary.visitType(),
                summary.status(), summary.createdAt(), summary.updatedAt(), summary.submittedAt(),
                Appointment.canDeleteDraft(summary.status(), summary.submittedAt(), summary.requestReference()),
                proposalVisible ? slot : null,
                !booked ? null
                        : new ConfirmedBooking(summary.appointmentNumber(), summary.confirmedAt(), slot),
                patientId, patientName);
    }
}
