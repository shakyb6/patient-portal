package com.patientportal.domain.reservation.repository;

import com.patientportal.domain.reservation.model.ResourceReservation;
import com.patientportal.domain.resource.model.ResourceReference;

import java.util.List;
import java.time.Instant;
import java.util.Optional;

public interface ResourceReservationRepository {
    void save(ResourceReservation reservation);

    Optional<ResourceReservation> findById(String reservationId);

    List<ResourceReservation> findActiveByResource(ResourceReference resource);

    List<ResourceReservation> findExpiredHolds(Instant now, int limit);
}
