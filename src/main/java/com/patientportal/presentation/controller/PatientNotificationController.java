package com.patientportal.presentation.controller;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.notification.NotificationPortalService;
import com.patientportal.presentation.dto.response.NotificationResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/patient/notifications")
public class PatientNotificationController {
    private final NotificationPortalService service;

    public PatientNotificationController(NotificationPortalService service) {
        this.service = service;
    }

    @GetMapping
    public NotificationResponse.Page list(@AuthenticationPrincipal AuthenticatedUser user,
                                          @RequestParam(defaultValue = "0") @Min(0) int page,
                                          @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size)
            throws ServletRequestBindingException {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new ServletRequestBindingException("Notification page offset is too large");
        }
        return NotificationResponse.Page.from(service.listOwn(user, page, size), page, size);
    }
}
