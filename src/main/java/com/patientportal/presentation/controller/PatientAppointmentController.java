package com.patientportal.presentation.controller;

import com.patientportal.application.appointment.AppointmentRequestService;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.presentation.dto.AppointmentDraftFields;
import com.patientportal.presentation.dto.response.AppointmentResponse;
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

@RestController
@RequestMapping(PatientAppointmentController.PATH)
public class PatientAppointmentController {
    static final String PATH = "/api/patient/appointments";

    private final AppointmentRequestService service;

    public PatientAppointmentController(AppointmentRequestService service) {
        this.service = service;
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
}
