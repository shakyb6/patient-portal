package com.patientportal.application.appointment.exception;

public class AppointmentAccessDeniedException extends RuntimeException {

    public AppointmentAccessDeniedException(String message) {
        super(message);
    }
}