package com.patientportal.domain.appointment.model;

import java.time.Instant;
import java.util.Objects;

public record SafetyReferral(String criterionId, String criterionVersion, Instant decidedAt,
                             Instant referredAt, Instant guidancePresentedAt) {
    public static final String DECISION = "BLOCK_AUTOMATED_SCHEDULING";
    public static final String REASON = "EMERGENCY_WARNING_SIGN";

    public SafetyReferral {
        Objects.requireNonNull(criterionId);
        Objects.requireNonNull(criterionVersion);
        Objects.requireNonNull(decidedAt);
        Objects.requireNonNull(referredAt);
        if (referredAt.isBefore(decidedAt)
                || (guidancePresentedAt != null && guidancePresentedAt.isBefore(referredAt))) {
            throw new IllegalArgumentException("Invalid safety referral timestamps");
        }
    }

    public SafetyReferral recordPresentation(Instant presentedAt) {
        return new SafetyReferral(criterionId, criterionVersion, decidedAt, referredAt, presentedAt);
    }
}
