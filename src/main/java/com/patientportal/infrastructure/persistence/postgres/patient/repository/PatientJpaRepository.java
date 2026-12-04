package com.patientportal.infrastructure.persistence.postgres.patient.repository;

import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PatientJpaRepository
        extends JpaRepository<PatientJpaEntity, String> {

    Optional<PatientJpaEntity> findByEmailIgnoreCase(
            String email
    );
}