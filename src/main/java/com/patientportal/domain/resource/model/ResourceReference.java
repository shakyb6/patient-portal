package com.patientportal.domain.resource.model;

import com.patientportal.domain.appointment.model.ResourceType;

public record ResourceReference(ResourceType resourceType, String resourceId) {
    public ResourceReference {
        if (resourceType == null || resourceId == null || resourceId.isBlank()) {
            throw new IllegalArgumentException("Resource type and ID are required");
        }
    }
}
