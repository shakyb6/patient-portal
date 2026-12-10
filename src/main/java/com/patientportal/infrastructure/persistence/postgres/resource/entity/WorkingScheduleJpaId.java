package com.patientportal.infrastructure.persistence.postgres.resource.entity;

import com.patientportal.domain.appointment.model.ResourceType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.io.Serializable;

@Embeddable
public record WorkingScheduleJpaId(
        @Enumerated(EnumType.STRING)
        @Column(name = "resource_type")
        ResourceType resourceType,
        @Column(name = "resource_id")
        String resourceId
) implements Serializable {
}
