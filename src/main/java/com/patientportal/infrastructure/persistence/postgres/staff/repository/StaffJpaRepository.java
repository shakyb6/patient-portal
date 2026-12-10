package com.patientportal.infrastructure.persistence.postgres.staff.repository;

import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.infrastructure.persistence.postgres.staff.entity.StaffJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StaffJpaRepository
        extends JpaRepository<StaffJpaEntity, String> {

    Optional<StaffJpaEntity> findByEmailIgnoreCase(
            String email
    );

    List<StaffJpaEntity> findByStaffTypeAndActiveTrue(StaffType type);
}
