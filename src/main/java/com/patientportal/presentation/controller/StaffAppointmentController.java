package com.patientportal.presentation.controller;

import com.patientportal.application.appointment.CandidateRetries;

import com.patientportal.application.appointment.AppointmentLifecycleService;
import com.patientportal.application.appointment.StaffAppointmentMonitoringService;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.presentation.dto.ProposalAction;
import com.patientportal.presentation.dto.response.AppointmentResponse;
import com.patientportal.presentation.dto.response.PatientAppointmentResponses;
import com.patientportal.presentation.dto.response.StaffAppointmentResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/staff/appointments")
public class StaffAppointmentController {
    private final AppointmentLifecycleService lifecycle;
    private final StaffAppointmentMonitoringService monitoring;
    private final PatientAppointmentResponses responses;

    public StaffAppointmentController(AppointmentLifecycleService lifecycle, StaffAppointmentMonitoringService monitoring,
                                      PatientAppointmentResponses responses) {
        this.lifecycle = lifecycle;
        this.monitoring = monitoring;
        this.responses = responses;
    }

    @GetMapping("/dashboard")
    public StaffAppointmentResponse.Dashboard dashboard(@AuthenticationPrincipal AuthenticatedUser user) {
        return StaffAppointmentResponse.Dashboard.from(monitoring.counts(user));
    }

    @GetMapping
    public StaffAppointmentResponse.SearchPage search(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) VisitType visitType,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size
    ) throws ServletRequestBindingException {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new ServletRequestBindingException("Appointment page offset is too large");
        }
        var results = monitoring.search(user, q, status, visitType, page, size);
        return new StaffAppointmentResponse.SearchPage(
                responses.staffSummaries(results.page().items(), results.patientNames()), page, size, results.page().totalItems());
    }

    @GetMapping("/{id}")
    public StaffAppointmentResponse detail(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        var detail = monitoring.detail(user, id);
        return responses.staffDetail(detail.appointment(), detail.patientName());
    }

    @GetMapping("/{id}/triage")
    public List<StaffAppointmentResponse.Triage> triage(@AuthenticationPrincipal AuthenticatedUser user,
                                                        @PathVariable String id) {
        return monitoring.triageDetail(user, id).stream().map(StaffAppointmentResponse.Triage::from).toList();
    }

    @PostMapping("/{id}/triage/retry")
    public StaffAppointmentResponse.Retry retry(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                                @Valid @RequestBody ProposalAction request) {
        var outcome = CandidateRetries.run(() -> monitoring.retry(user, id, request.expectedUpdatedAt()));
        return new StaffAppointmentResponse.Retry(
                responses.staffDetail(outcome.detail().appointment(), outcome.detail().patientName()),
                outcome.assessments().stream().map(StaffAppointmentResponse.Triage::from).toList());
    }

    @PostMapping("/{id}/complete")
    public AppointmentResponse complete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                        @Valid @RequestBody ProposalAction request) {
        return responses.detail(lifecycle.complete(user, id, request.expectedUpdatedAt()));
    }

    @PostMapping("/{id}/no-show")
    public AppointmentResponse noShow(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                      @Valid @RequestBody ProposalAction request) {
        return responses.detail(lifecycle.markNoShow(user, id, request.expectedUpdatedAt()));
    }
}
