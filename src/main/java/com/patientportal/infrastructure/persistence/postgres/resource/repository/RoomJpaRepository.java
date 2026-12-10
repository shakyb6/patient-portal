package com.patientportal.infrastructure.persistence.postgres.resource.repository;

import com.patientportal.infrastructure.persistence.postgres.resource.entity.RoomJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoomJpaRepository extends JpaRepository<RoomJpaEntity, String> {
    List<RoomJpaEntity> findByFacility_FacilityIdAndActiveTrue(String facilityId);
}
