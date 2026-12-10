package com.patientportal.presentation.controller;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.records.InsuranceService;
import com.patientportal.presentation.dto.request.InsuranceDecisionRequest;
import com.patientportal.presentation.dto.response.InsuranceResponse;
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

@RestController
@RequestMapping("/api/staff/insurance")
public class StaffInsuranceController {
    private final InsuranceService service;

    public StaffInsuranceController(InsuranceService service) {
        this.service = service;
    }

    @GetMapping
    public InsuranceResponse.Queue listPending(@AuthenticationPrincipal AuthenticatedUser user,
                                               @RequestParam(defaultValue = "0") @Min(0) int page,
                                               @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size)
            throws ServletRequestBindingException {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new ServletRequestBindingException("Insurance queue page offset is too large");
        }
        return InsuranceResponse.Queue.from(service.listPending(user, page, size), page, size);
    }

    @GetMapping("/{id}")
    public InsuranceResponse.Detail detail(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return InsuranceResponse.Detail.from(service.getForReview(user, id));
    }

    @PostMapping("/{id}/decision")
    public InsuranceResponse review(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                    @Valid @RequestBody InsuranceDecisionRequest request) {
        return InsuranceResponse.from(service.review(user, id, request.status(), request.rejectionReason()));
    }
}
