package com.patientportal.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record RescheduleAppointmentRequest(
        @NotNull LocalDateTime expectedUpdatedAt,
        @NotBlank String replacementAppointmentId,
        @NotNull LocalDateTime replacementExpectedUpdatedAt
) {
}
