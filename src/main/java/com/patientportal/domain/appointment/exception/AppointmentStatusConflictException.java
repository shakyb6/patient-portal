package com.patientportal.domain.appointment.exception;

import com.patientportal.domain.appointment.model.AppointmentStatus;

public class AppointmentStatusConflictException extends IllegalStateException {
    public AppointmentStatusConflictException(AppointmentStatus expected, AppointmentStatus actual) {
        super("Expected status: " + expected + ", but current status is: " + actual);
    }
}
