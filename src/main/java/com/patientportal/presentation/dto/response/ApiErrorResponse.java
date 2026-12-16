package com.patientportal.presentation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.List;

public record ApiErrorResponse(
        int status,
        String error,
        String message,
        LocalDateTime timestamp,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<AppointmentResponse.FieldError> validationErrors
) {
    public ApiErrorResponse(int status, String error, String message, LocalDateTime timestamp) {
        this(status, error, message, timestamp, List.of());
    }
}
