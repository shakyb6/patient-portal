package com.patientportal.presentation.controller;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.patient.PatientResourceCatalog;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/patient")
public class PatientResourceCatalogController {
    private final PatientResourceCatalog catalog;

    public PatientResourceCatalogController(PatientResourceCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/doctors")
    public List<DoctorOption> doctors(@AuthenticationPrincipal AuthenticatedUser user) {
        return catalog.doctors(user).stream()
                .map(doctor -> new DoctorOption(doctor.getStaffId(), doctor.getFullName(), doctor.getSpecialization()))
                .toList();
    }

    @GetMapping("/facilities")
    public List<FacilityOption> facilities(@AuthenticationPrincipal AuthenticatedUser user) {
        return catalog.facilities(user).stream()
                .map(facility -> new FacilityOption(facility.getFacilityId(), facility.getName()))
                .toList();
    }

    public record DoctorOption(String doctorId, String fullName, String specialization) {
    }

    public record FacilityOption(String facilityId, String name) {
    }
}
