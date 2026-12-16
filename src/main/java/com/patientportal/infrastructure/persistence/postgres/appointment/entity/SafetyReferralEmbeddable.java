package com.patientportal.infrastructure.persistence.postgres.appointment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.Instant;

@Embeddable
public record SafetyReferralEmbeddable(
        @Column(name = "safety_decision") String decision,
        @Column(name = "safety_reason_code") String reasonCode,
        @Column(name = "safety_criterion_id") String criterionId,
        @Column(name = "safety_criterion_version") String criterionVersion,
        @Column(name = "safety_decided_at") Instant decidedAt,
        @Column(name = "safety_referred_at") Instant referredAt,
        @Column(name = "safety_guidance_presented_at") Instant guidancePresentedAt
) {
}
