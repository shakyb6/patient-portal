package com.patientportal.presentation.controller;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.notification.NotificationPortalService;
import com.patientportal.domain.notification.model.ReminderSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/admin/reminder-settings")
public class AdminReminderSettingsController {
    private final NotificationPortalService service;

    public AdminReminderSettingsController(NotificationPortalService service) {
        this.service = service;
    }

    @GetMapping
    public SettingsResponse get(@AuthenticationPrincipal AuthenticatedUser user) {
        return new SettingsResponse(service.getSetting(user).map(ReminderSettings::daysBefore).orElse(null));
    }

    @PutMapping
    public SettingsResponse update(@AuthenticationPrincipal AuthenticatedUser user,
                                   @Valid @RequestBody UpdateSettings request) {
        return new SettingsResponse(service.updateSetting(user, request.daysBefore().intValueExact()).daysBefore());
    }

    public record SettingsResponse(Integer daysBefore) {
    }

    public record UpdateSettings(
            @NotNull @Digits(integer = 2, fraction = 0)
            @Min(ReminderSettings.MIN_DAYS) @Max(ReminderSettings.MAX_DAYS) BigDecimal daysBefore
    ) {
    }
}
