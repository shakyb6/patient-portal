package com.patientportal.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record CancelAppointmentRequest(@NotNull LocalDateTime expectedUpdatedAt, @NotBlank String reason) {
}
