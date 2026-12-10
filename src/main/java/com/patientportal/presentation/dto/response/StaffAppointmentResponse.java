package com.patientportal.presentation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.AppointmentSummary;
import com.patientportal.domain.appointment.repository.AppointmentRepository.AppointmentPage;
import com.patientportal.domain.triage.model.TriageAssessment;
import com.patientportal.domain.triage.model.TriageAssessmentStatus;
import com.patientportal.domain.triage.model.TriageAuditEvent;
import com.patientportal.domain.triage.model.TriageReasonCode;
import com.patientportal.domain.triage.model.TriageResult;
import com.patientportal.domain.triage.model.UrgencyBand;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record StaffAppointmentResponse(
        AppointmentSummaryResponse appointment, List<AppointmentResponse.FieldError> validationErrors,
        @JsonInclude(JsonInclude.Include.NON_NULL) AppointmentResponse.Lifecycle lifecycle
) {
    public static StaffAppointmentResponse from(Appointment appointment) {
        return new StaffAppointmentResponse(AppointmentSummaryResponse.from(AppointmentSummary.from(appointment)),
                AppointmentResponse.fieldErrors(appointment), AppointmentResponse.Lifecycle.from(appointment));
    }

    public record Dashboard(long total, Map<AppointmentStatus, Long> countsByStatus) {
        public static Dashboard from(Map<AppointmentStatus, Long> counts) {
            return new Dashboard(counts.values().stream().mapToLong(Long::longValue).sum(), counts);
        }
    }

    public record SearchPage(List<AppointmentSummaryResponse> items, int page, int size, long totalItems) {
        public static SearchPage from(AppointmentPage results, int page, int size) {
            return new SearchPage(results.items().stream().map(AppointmentSummaryResponse::from).toList(),
                    page, size, results.totalItems());
        }
    }

    public record Retry(StaffAppointmentResponse appointment, List<Triage> assessments) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Triage(String assessmentId, TriageAssessmentStatus status, Integer urgencyScore,
                         UrgencyBand urgencyBand, List<AuditEvent> auditHistory) {
        public static Triage from(TriageAssessment assessment) {
            TriageResult result = assessment.getResult().orElse(null);
            return new Triage(assessment.getAssessmentId(), assessment.getStatus(),
                    result == null ? null : result.urgencyScore().value(), result == null ? null : result.urgencyBand(),
                    assessment.getAuditHistory().stream()
                            .map(event -> new AuditEvent(event.event(), event.occurredAt(), event.reasonCode())).toList());
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AuditEvent(TriageAuditEvent event, Instant occurredAt, TriageReasonCode reasonCode) {
    }
}
