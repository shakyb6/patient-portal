package com.patientportal.application.appointment;

import com.patientportal.domain.resource.model.ResourceReference;

import java.util.List;

public interface BookingLocks {
    void acquire(String patientId, List<ResourceReference> resources);
}
