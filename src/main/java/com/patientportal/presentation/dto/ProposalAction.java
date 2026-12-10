package com.patientportal.presentation.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record ProposalAction(@NotNull LocalDateTime expectedUpdatedAt) {
}
