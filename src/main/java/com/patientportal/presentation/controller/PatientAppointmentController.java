package com.patientportal.presentation.controller;

import com.patientportal.application.appointment.AppointmentBookingService;
import com.patientportal.application.appointment.AppointmentLifecycleService;
import com.patientportal.application.appointment.AppointmentRequestService;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.presentation.dto.AppointmentDraftFields;
import com.patientportal.presentation.dto.CancelAppointmentRequest;
import com.patientportal.presentation.dto.ProposalAction;
import com.patientportal.presentation.dto.RescheduleAppointmentRequest;
import com.patientportal.presentation.dto.response.AppointmentResponse;
import com.patientportal.presentation.dto.response.AppointmentSummaryResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping(PatientAppointmentController.PATH)
public class PatientAppointmentController {
    static final String PATH = "/api/patient/appointments";

    private final AppointmentRequestService service;
    private final AppointmentBookingService booking;
    private final AppointmentLifecycleService lifecycle;

    public PatientAppointmentController(AppointmentRequestService service, AppointmentBookingService booking,
                                        AppointmentLifecycleService lifecycle) {
        this.service = service;
        this.booking = booking;
        this.lifecycle = lifecycle;
    }

    @PostMapping
    public ResponseEntity<AppointmentResponse> createDraft(@AuthenticationPrincipal AuthenticatedUser user) {
        AppointmentResponse draft = AppointmentResponse.from(service.createDraft(user));
        return ResponseEntity.created(UriComponentsBuilder.fromPath(PATH)
                .pathSegment(draft.appointmentId()).build().toUri()).body(draft);
    }

    @GetMapping("/{id}")
    public AppointmentResponse getAppointment(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return AppointmentResponse.from(service.getMyAppointment(user, id));
    }

    @GetMapping
    public List<AppointmentSummaryResponse> listRequests(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.listMyRequests(user).stream().map(AppointmentSummaryResponse::from).toList();
    }

    @PutMapping("/{id}")
    public AppointmentResponse updateDraft(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
            @Valid @RequestBody AppointmentDraftFields draft) {
        return AppointmentResponse.from(service.updateDraft(user, id, draft.toCommand()));
    }

    @PostMapping("/{id}/submit")
    public AppointmentResponse submitRequest(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return AppointmentResponse.from(service.submitRequest(user, id));
    }

    @PostMapping("/{id}/reopen")
    public AppointmentResponse reopenDraft(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return AppointmentResponse.from(service.reopenDraft(user, id));
    }

    @PostMapping("/{id}/proposal/accept")
    public AppointmentResponse acceptProposal(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
            @Valid @RequestBody ProposalAction action
    ) {
        return booking.accept(user, id, action.expectedUpdatedAt()).map(AppointmentResponse::from)
                .orElseThrow(() -> new AppointmentStatusConflictException("The proposed slot is no longer bookable"));
    }

    @PostMapping("/{id}/proposal/reject")
    public AppointmentResponse rejectProposal(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
            @Valid @RequestBody ProposalAction action
    ) {
        return AppointmentResponse.from(booking.reject(user, id, action.expectedUpdatedAt()));
    }

    @PostMapping("/{id}/proposal/alternative")
    public AppointmentResponse requestAlternative(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
            @Valid @RequestBody ProposalAction action
    ) {
        return AppointmentResponse.from(booking.alternative(user, id, action.expectedUpdatedAt()));
    }

    @PostMapping("/{id}/cancel")
    public AppointmentResponse cancel(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                      @Valid @RequestBody CancelAppointmentRequest request) {
        return AppointmentResponse.from(lifecycle.cancel(user, id, request.expectedUpdatedAt(), request.reason()));
    }

    @PostMapping("/{id}/reschedule")
    public AppointmentResponse reschedule(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                          @Valid @RequestBody RescheduleAppointmentRequest request) {
        return AppointmentResponse.from(lifecycle.reschedule(user, id, request.expectedUpdatedAt(),
                request.replacementAppointmentId(), request.replacementExpectedUpdatedAt()), id);
    }

    @GetMapping("/upcoming")
    public List<AppointmentResponse> upcoming(@AuthenticationPrincipal AuthenticatedUser user) {
        return lifecycle.upcoming(user).stream().map(AppointmentResponse::from).toList();
    }

    @GetMapping("/history")
    public List<AppointmentResponse> history(@AuthenticationPrincipal AuthenticatedUser user) {
        return lifecycle.history(user).stream().map(AppointmentResponse::from).toList();
    }
}
