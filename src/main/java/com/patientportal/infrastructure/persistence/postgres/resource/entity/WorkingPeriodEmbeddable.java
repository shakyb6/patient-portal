package com.patientportal.infrastructure.persistence.postgres.resource.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.DayOfWeek;

@Embeddable
public record WorkingPeriodEmbeddable(
        @Enumerated(EnumType.STRING)
        @Column(name = "working_day", nullable = false)
        DayOfWeek day,
        @Column(name = "start_nanos", nullable = false)
        long startNanos,
        @Column(name = "end_nanos", nullable = false)
        long endNanos
) {
}
