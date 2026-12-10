package com.patientportal.domain.resource.repository;

import com.patientportal.domain.resource.model.Facility;

import java.util.List;
import java.util.Optional;

public interface FacilityRepository {
    void save(Facility facility);

    Optional<Facility> findById(String facilityId);

    List<Facility> findActive();
}
