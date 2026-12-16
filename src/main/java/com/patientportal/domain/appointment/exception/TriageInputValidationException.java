package com.patientportal.domain.appointment.exception;

import com.patientportal.domain.appointment.model.ValidationError;

import java.util.List;

public class TriageInputValidationException extends RuntimeException {
    private final List<ValidationError> errors;

    public TriageInputValidationException(List<ValidationError> errors) {
        super("Clinical input is invalid");
        this.errors = List.copyOf(errors);
    }

    public List<ValidationError> errors() {
        return errors;
    }
}
