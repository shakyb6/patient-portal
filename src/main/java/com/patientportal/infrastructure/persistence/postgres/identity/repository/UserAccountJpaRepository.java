package com.patientportal.infrastructure.persistence.postgres.identity.repository;

import com.patientportal.infrastructure.persistence.postgres.identity.entity.UserAccountJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserAccountJpaRepository
        extends JpaRepository<UserAccountJpaEntity, String> {

    Optional<UserAccountJpaEntity> findByEmailIgnoreCase(
            String email
    );

    Optional<UserAccountJpaEntity> findByHolderId(
            String holderId
    );
}