package com.patientportal.infrastructure.persistence.postgres.resource.repository;

import com.patientportal.infrastructure.persistence.postgres.resource.entity.FacilityJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FacilityJpaRepository extends JpaRepository<FacilityJpaEntity, String> {
    List<FacilityJpaEntity> findByActiveTrue();
}
