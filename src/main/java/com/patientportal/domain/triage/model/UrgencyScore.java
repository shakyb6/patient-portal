package com.patientportal.domain.triage.model;

public record UrgencyScore(int value) {
    public UrgencyScore {
        if (value < 0 || value > 100) {
            throw new IllegalArgumentException("Urgency score must be between 0 and 100");
        }
    }

    public UrgencyBand band() {
        if (value <= 30) {
            return UrgencyBand.ROUTINE;
        }
        if (value <= 60) {
            return UrgencyBand.SOON;
        }
        if (value <= 80) {
            return UrgencyBand.URGENT;
        }
        return UrgencyBand.EMERGENCY;
    }
}
