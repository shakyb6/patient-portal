package com.patientportal.infrastructure.persistence.postgres.reservation.adapter;

import com.patientportal.domain.reservation.model.ResourceReservation;
import com.patientportal.domain.reservation.model.ResourceReservationStatus;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.infrastructure.persistence.postgres.reservation.mapper.ResourceReservationMapper;
import com.patientportal.infrastructure.persistence.postgres.reservation.repository.ResourceReservationJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresResourceReservationRepository implements ResourceReservationRepository {
    private final ResourceReservationJpaRepository jpaRepository;
    private final ResourceReservationMapper mapper;

    public PostgresResourceReservationRepository(
            ResourceReservationJpaRepository jpaRepository, ResourceReservationMapper mapper
    ) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void save(ResourceReservation reservation) {
        Objects.requireNonNull(reservation, "Reservation is required");
        var existing = jpaRepository.findById(reservation.getReservationId());
        if (existing.isPresent()) {
            mapper.updateEntity(reservation, existing.get());
            return;
        }
        jpaRepository.save(mapper.toNewEntity(reservation));
    }

    @Override
    public Optional<ResourceReservation> findById(String reservationId) {
        return jpaRepository.findById(reservationId).map(mapper::toDomain);
    }

    @Override
    public List<ResourceReservation> findActiveByResource(ResourceReference resource) {
        return jpaRepository.findActiveByResource(resource.resourceType(), resource.resourceId())
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<ResourceReservation> findExpiredHolds(Instant now, int limit) {
        return jpaRepository.findByHoldStatusAndHoldExpiresAtLessThanEqualOrderByHoldExpiresAtAscReservationIdAsc(
                ResourceReservationStatus.HELD, now, PageRequest.of(0, limit))
                .stream().map(mapper::toDomain).toList();
    }
}
