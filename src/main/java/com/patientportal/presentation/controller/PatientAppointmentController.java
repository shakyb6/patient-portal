package com.patientportal.presentation.controller;

import com.patientportal.application.appointment.AppointmentBookingService;
import com.patientportal.application.appointment.AppointmentLifecycleService;
import com.patientportal.application.appointment.AppointmentRequestService;
import com.patientportal.application.appointment.CandidateRetries;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.presentation.dto.AppointmentDraftFields;
import com.patientportal.presentation.dto.CancelAppointmentRequest;
import com.patientportal.presentation.dto.ProposalAction;
import com.patientportal.presentation.dto.RescheduleAppointmentRequest;
import com.patientportal.presentation.dto.response.AppointmentResponse;
import com.patientportal.presentation.dto.response.AppointmentSummaryResponse;
import com.patientportal.presentation.dto.response.PatientAppointmentResponses;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@RestController
@RequestMapping(PatientAppointmentController.PATH)
public class PatientAppointmentController {
    static final String PATH = "/api/patient/appointments";

    private final AppointmentRequestService service;
    private final AppointmentBookingService booking;
    private final AppointmentLifecycleService lifecycle;
    private final PatientAppointmentResponses responses;

    public PatientAppointmentController(AppointmentRequestService service, AppointmentBookingService booking,
                                        AppointmentLifecycleService lifecycle, PatientAppointmentResponses responses) {
        this.service = service;
        this.booking = booking;
        this.lifecycle = lifecycle;
        this.responses = responses;
    }

    @PostMapping
    public ResponseEntity<AppointmentResponse> createDraft(@AuthenticationPrincipal AuthenticatedUser user) {

        AppointmentResponse draft =
                responses.detail(service.createDraft(user));

        return ResponseEntity.created(
                UriComponentsBuilder.fromPath(PATH)
                        .pathSegment(draft.appointmentId())
                        .build()
                        .toUri()
        ).body(draft);
    }

    @GetMapping("/{id}")
    public AppointmentResponse getAppointment(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return responses.detail(service.getMyAppointment(user, id));
    }

    @GetMapping
    public List<AppointmentSummaryResponse> listRequests(@AuthenticationPrincipal AuthenticatedUser user) {
        return responses.summaries(service.listMyRequests(user));
    }

    @PutMapping("/{id}")
    public AppointmentResponse updateDraft(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
            @Valid @RequestBody AppointmentDraftFields draft) {
        return responses.detail(service.updateDraft(user, id, draft.toCommand()));
    }

    @PostMapping("/{id}/submit")
    public AppointmentResponse submitRequest(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return responses.detail(CandidateRetries.run(() -> service.submitRequest(user, id)));
    }

    @PostMapping("/{id}/emergency-guidance/presented")
    public ResponseEntity<Void> recordEmergencyGuidancePresentation(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        service.recordEmergencyGuidancePresentation(user, id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDraft(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                            @RequestParam String expectedUpdatedAt) throws ServletRequestBindingException {
        LocalDateTime revision;
        try {
            revision = LocalDateTime.parse(expectedUpdatedAt);
        } catch (DateTimeParseException failure) {
            throw new ServletRequestBindingException("Invalid appointment revision", failure);
        }
        service.deleteDraft(user, id, revision);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/reopen")
    public AppointmentResponse reopenDraft(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return responses.detail(service.reopenDraft(user, id));
    }

    @PostMapping("/{id}/proposal/accept")
    public AppointmentResponse acceptProposal(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
            @Valid @RequestBody ProposalAction action
    ) {
        return booking.accept(user, id, action.expectedUpdatedAt()).map(responses::detail)
                .orElseThrow(() -> new AppointmentStatusConflictException("The proposed slot is no longer bookable"));
    }

    @PostMapping("/{id}/proposal/reject")
    public AppointmentResponse rejectProposal(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
            @Valid @RequestBody ProposalAction action
    ) {
        return booking.reject(user, id, action.expectedUpdatedAt()).map(responses::detail)
                .orElseThrow(() -> new AppointmentStatusConflictException("Appointment proposal has expired"));
    }

    @PostMapping("/{id}/proposal/alternative")
    public AppointmentResponse requestAlternative(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
            @Valid @RequestBody ProposalAction action
    ) {
        return responses.detail(CandidateRetries.run(() -> booking.alternative(user, id, action.expectedUpdatedAt())));
    }

    @PostMapping("/{id}/cancel")
    public AppointmentResponse cancel(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                      @Valid @RequestBody CancelAppointmentRequest request) {
        return responses.detail(lifecycle.cancel(user, id, request.expectedUpdatedAt(), request.reason()));
    }

    @PostMapping("/{id}/reschedule")
    public AppointmentResponse reschedule(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                          @Valid @RequestBody RescheduleAppointmentRequest request) {
        return lifecycle.reschedule(user, id, request.expectedUpdatedAt(),
                        request.replacementAppointmentId(), request.replacementExpectedUpdatedAt())
                .map(replacement -> responses.detail(replacement, id))
                .orElseThrow(() -> new AppointmentStatusConflictException("The replacement proposal has expired"));
    }

    @GetMapping("/upcoming")
    public List<AppointmentResponse> upcoming(@AuthenticationPrincipal AuthenticatedUser user) {
        return responses.details(lifecycle.upcoming(user));
    }

    @GetMapping("/history")
    public List<AppointmentResponse> history(@AuthenticationPrincipal AuthenticatedUser user) {
        return responses.details(lifecycle.history(user));
    }
}
