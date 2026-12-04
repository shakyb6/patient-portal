package com.patientportal.infrastructure.persistence.postgres.staff.repository;

import com.patientportal.infrastructure.persistence.postgres.staff.entity.StaffJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StaffJpaRepository
        extends JpaRepository<StaffJpaEntity, String> {

    Optional<StaffJpaEntity> findByEmailIgnoreCase(
            String email
    );
}