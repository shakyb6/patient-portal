package com.patientportal.domain.appointment.model;

public enum VisitType {

    CONSULTATION,
    FOLLOW_UP,
    LAB,
    IMMUNIZATION,
    PROCEDURE;

    public boolean usesMlTriage() {
        return switch (this) {
            case CONSULTATION, FOLLOW_UP -> true;
            case LAB, IMMUNIZATION, PROCEDURE -> false;
        };
    }
}
