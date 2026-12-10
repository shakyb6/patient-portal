package com.patientportal.infrastructure.persistence.postgres.resource.repository;

import com.patientportal.infrastructure.persistence.postgres.resource.entity.WorkingScheduleJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.resource.entity.WorkingScheduleJpaId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkingScheduleJpaRepository extends JpaRepository<WorkingScheduleJpaEntity, WorkingScheduleJpaId> {
}
