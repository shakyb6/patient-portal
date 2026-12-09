package com.patientportal.domain.reservation.repository;

import com.patientportal.domain.reservation.model.ResourceReservation;

import java.util.Optional;

public interface ResourceReservationRepository {
    void save(ResourceReservation reservation);

    Optional<ResourceReservation> findById(String reservationId);
}
