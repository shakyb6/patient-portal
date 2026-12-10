package com.patientportal.presentation.controller;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.records.PatientRecordsService;
import com.patientportal.presentation.dto.response.BillResponse;
import com.patientportal.presentation.dto.response.LabReportResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/patient")
public class PatientRecordsController {
    private final PatientRecordsService service;

    public PatientRecordsController(PatientRecordsService service) {
        this.service = service;
    }

    @GetMapping("/bills")
    public List<BillResponse> listBills(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.listBills(user).stream().map(BillResponse::from).toList();
    }

    @GetMapping("/bills/{id}")
    public BillResponse getBill(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return BillResponse.from(service.getBill(user, id));
    }

    @GetMapping("/lab-reports")
    public List<LabReportResponse.Summary> listReports(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.listReports(user).stream().map(LabReportResponse.Summary::from).toList();
    }

    @GetMapping("/lab-reports/{id}")
    public LabReportResponse getReport(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return LabReportResponse.from(service.getReport(user, id));
    }
}
