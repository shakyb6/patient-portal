package com.patientportal.domain.appointment.model;

import java.util.Set;

public record ResourceRequirements(
        Set<ResourceType> requiredResources
) {

    public ResourceRequirements {

        requiredResources = requiredResources == null
                ? null
                : Set.copyOf(requiredResources);
    }

    public boolean requires(ResourceType resourceType) {

        return requiredResources != null
                && requiredResources.contains(resourceType);
    }
}