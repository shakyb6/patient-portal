package com.patientportal.presentation.controller;

import ca.uhn.fhir.context.FhirContext;
import com.patientportal.application.appointment.AppointmentLifecycleService;
import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.patient.PatientProfileService;
import com.patientportal.application.patient.exception.PatientNotFoundException;
import org.hl7.fhir.instance.model.api.IBaseResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/patient/fhir", produces = "application/fhir+json")
public class PatientFhirController {
    private static final FhirContext R4 = FhirContext.forR4();
    private static final MediaType FHIR_JSON = MediaType.parseMediaType("application/fhir+json");
    private final PatientProfileService profiles;
    private final AppointmentLifecycleService bookings;
    private final PatientFhirMapper mapper;

    PatientFhirController(PatientProfileService profiles, AppointmentLifecycleService bookings, PatientFhirMapper mapper) {
        this.profiles = profiles;
        this.bookings = bookings;
        this.mapper = mapper;
    }

    @GetMapping("/profile")
    public ResponseEntity<String> profile(@AuthenticationPrincipal AuthenticatedUser user) {
        return json(mapper.patient(profiles.getMyProfile(user)));
    }

    @GetMapping("/appointments")
    public ResponseEntity<String> appointments(@AuthenticationPrincipal AuthenticatedUser user) {
        return json(mapper.appointments(bookings.confirmedBookings(user)));
    }

    @GetMapping("/appointments/{id}")
    public ResponseEntity<String> appointment(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return json(mapper.appointment(bookings.confirmedBooking(user, id)));
    }

    @ExceptionHandler({PatientNotFoundException.class, AppointmentNotFoundException.class})
    public ResponseEntity<Void> notFound() {
        return ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
    }

    private static ResponseEntity<String> json(IBaseResource resource) {
        return ResponseEntity.ok().contentType(FHIR_JSON).cacheControl(CacheControl.noStore())
                .body(R4.newJsonParser().encodeResourceToString(resource));
    }
}
