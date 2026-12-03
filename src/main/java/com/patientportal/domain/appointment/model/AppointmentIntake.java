package com.patientportal.domain.appointment.model;

public record AppointmentIntake(
        VisitType visitType,
        String reasonForVisit,
        String symptoms,
        String symptomDuration
) {
}