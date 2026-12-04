package com.patientportal.domain.appointment.model;

public enum AppointmentStatus {

    DRAFT,
    SUBMITTED,
    VALIDATED,
    INVALID,

    UNDER_TRIAGE,
    TRIAGE_PENDING,
    REFERRED_TO_CLINICAL_STAFF,

    AWAITING_PROPOSAL,
    AWAITING_PATIENT_RESPONSE,
    PROPOSAL_ACCEPTED,
    PROPOSAL_REJECTED,

    CONFIRMED,
    CANCELLED,
    RESCHEDULED,
    COMPLETED,
    NO_SHOW;


    public boolean isTerminal() {

        return switch (this) {
            case CANCELLED,
                 RESCHEDULED,
                 COMPLETED,
                 NO_SHOW -> true;

            default -> false;
        };
    }
}