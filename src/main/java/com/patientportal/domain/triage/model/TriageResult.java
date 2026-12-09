package com.patientportal.domain.triage.model;

import java.util.Objects;

public record TriageResult(UrgencyScore urgencyScore) {
    public TriageResult {
        Objects.requireNonNull(urgencyScore, "Urgency score is required");
    }

    public UrgencyBand urgencyBand() {
        return urgencyScore.band();
    }
}
