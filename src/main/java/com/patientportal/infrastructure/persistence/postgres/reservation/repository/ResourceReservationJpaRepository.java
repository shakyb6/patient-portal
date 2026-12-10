package com.patientportal.infrastructure.persistence.postgres.reservation.repository;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.infrastructure.persistence.postgres.reservation.entity.ResourceReservationJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ResourceReservationJpaRepository extends JpaRepository<ResourceReservationJpaEntity, String> {
    @Query("""
            select reservation
            from ResourceReservationJpaEntity reservation
            join reservation.resourceIds allocation
            where key(allocation) = :resourceType
              and value(allocation) = :resourceId
              and reservation.releasedAt.timestamp is null
            """)
    List<ResourceReservationJpaEntity> findActiveByResource(
            @Param("resourceType") ResourceType resourceType, @Param("resourceId") String resourceId
    );
}
