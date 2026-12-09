package com.patientportal.infrastructure.persistence.postgres.reservation.repository;

import com.patientportal.infrastructure.persistence.postgres.reservation.entity.ResourceReservationJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResourceReservationJpaRepository extends JpaRepository<ResourceReservationJpaEntity, String> {
}
