package com.patientportal.domain.resource.repository;

import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.model.WorkingSchedule;

import java.util.Optional;

public interface WorkingScheduleRepository {
    void save(WorkingSchedule schedule);

    Optional<WorkingSchedule> findByResource(ResourceReference resource);
}

