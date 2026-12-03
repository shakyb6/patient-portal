package com.patientportal.domain.appointment.model;

public record TriageConsent(
        Boolean automatedTriageAccepted,
        Boolean informationConfirmed
) {

    public boolean isComplete() {
        return Boolean.TRUE.equals(automatedTriageAccepted)
                && Boolean.TRUE.equals(informationConfirmed);
    }
}