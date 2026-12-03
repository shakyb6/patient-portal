package com.patientportal.domain.appointment.model;

public record ValidationError(
        String field,
        String message
) {
}