package com.patientportal.infrastructure.persistence.postgres.reservation.repository;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.infrastructure.persistence.postgres.reservation.entity.ResourceReservationJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.time.Instant;
import org.springframework.data.domain.Pageable;
import com.patientportal.domain.reservation.model.ResourceReservationStatus;

public interface ResourceReservationJpaRepository extends JpaRepository<ResourceReservationJpaEntity, String> {
    @Query("""
            select reservation
            from ResourceReservationJpaEntity reservation
            join reservation.resourceIds allocation
            where key(allocation) = :resourceType
              and value(allocation) = :resourceId
              and reservation.releasedAt.timestamp is null
              and (reservation.holdStatus is null or reservation.holdStatus in
                   (com.patientportal.domain.reservation.model.ResourceReservationStatus.HELD,
                    com.patientportal.domain.reservation.model.ResourceReservationStatus.RESERVED))
            """)
    List<ResourceReservationJpaEntity> findActiveByResource(
            @Param("resourceType") ResourceType resourceType, @Param("resourceId") String resourceId
    );

    List<ResourceReservationJpaEntity> findByHoldStatusAndHoldExpiresAtLessThanEqualOrderByHoldExpiresAtAscReservationIdAsc(
            ResourceReservationStatus status, Instant deadline, Pageable page);
}
