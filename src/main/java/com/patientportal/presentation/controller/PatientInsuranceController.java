package com.patientportal.presentation.controller;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.records.InsuranceService;
import com.patientportal.presentation.dto.request.InsuranceSubmissionRequest;
import com.patientportal.presentation.dto.response.InsuranceResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/patient/insurance")
public class PatientInsuranceController {
    private final InsuranceService service;

    public PatientInsuranceController(InsuranceService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<InsuranceResponse> submit(@AuthenticationPrincipal AuthenticatedUser user,
                                                     @Valid @RequestBody InsuranceSubmissionRequest request) {
        var policy = service.submit(user, request.insurerName(), request.memberNumber(), request.groupNumber());
        return ResponseEntity.created(URI.create("/api/patient/insurance/" + policy.insuranceId()))
                .body(InsuranceResponse.from(policy));
    }

    @GetMapping
    public List<InsuranceResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.listOwn(user).stream().map(InsuranceResponse::from).toList();
    }

    @GetMapping("/{id}")
    public InsuranceResponse.Detail detail(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return InsuranceResponse.Detail.from(service.getOwn(user, id));
    }
}
