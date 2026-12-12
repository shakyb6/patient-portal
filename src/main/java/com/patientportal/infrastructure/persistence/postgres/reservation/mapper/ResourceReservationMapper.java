package com.patientportal.infrastructure.persistence.postgres.reservation.mapper;

import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.reservation.model.ResourceReservation;
import com.patientportal.domain.reservation.model.ResourceReservationStatus;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaValues.PreciseTimestamp;
import com.patientportal.infrastructure.persistence.postgres.reservation.entity.ResourceReservationJpaEntity;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class ResourceReservationMapper {
    public ResourceReservation toDomain(ResourceReservationJpaEntity entity) {
        return ResourceReservation.restore(
                entity.getReservationId(), entity.getAppointmentId(),
                new TimeSlot(entity.getSlotStart().toLocalDateTime(), entity.getSlotEnd().toLocalDateTime()),
                entity.getResourceIds(), entity.getReservedAt().toLocalDateTime(),
                entity.getReleasedAt() == null ? null : entity.getReleasedAt().toLocalDateTime(),
                entity.getHoldExpiresAt(), entity.getHoldStatus());
    }

    public ResourceReservationJpaEntity toNewEntity(ResourceReservation reservation) {
        return new ResourceReservationJpaEntity(
                reservation.getReservationId(), reservation.getAppointmentId(),
                PreciseTimestamp.from(reservation.getTimeSlot().startTime()),
                PreciseTimestamp.from(reservation.getTimeSlot().endTime()),
                PreciseTimestamp.from(reservation.getReservedAt()),
                reservation.getReleasedAt().map(PreciseTimestamp::from).orElse(null),
                reservation.getResourceIds(), reservation.getExpiresAt(),
                reservation.getExpiresAt() == null ? null : reservation.getStatus());
    }

    public void updateEntity(ResourceReservation reservation, ResourceReservationJpaEntity entity) {
        ResourceReservation stored = toDomain(entity);
        if (!stored.getAppointmentId().equals(reservation.getAppointmentId())
                || !stored.getTimeSlot().equals(reservation.getTimeSlot())
                || !stored.getResourceIds().equals(reservation.getResourceIds())
                || !stored.getReservedAt().equals(reservation.getReservedAt())
                || !java.util.Objects.equals(stored.getExpiresAt(), reservation.getExpiresAt())) {
            throw new IllegalArgumentException("Reservation booking details cannot be changed");
        }

        if (stored.getStatus() != reservation.getStatus() && stored.getExpiresAt() != null) {
            if (stored.getStatus() != ResourceReservationStatus.HELD
                    && !(stored.getStatus() == ResourceReservationStatus.RESERVED
                    && reservation.getStatus() == ResourceReservationStatus.RELEASED)) {
                throw new IllegalArgumentException("Stored hold state cannot be changed");
            }
            entity.recordHoldStatus(reservation.getStatus());
        }

        if (stored.getReleasedAt().equals(reservation.getReleasedAt())) {
            return;
        }
        if (stored.getReleasedAt().isPresent()) {
            throw new IllegalArgumentException("Stored reservation release cannot be removed or changed");
        }

        LocalDateTime releasedAt = reservation.getReleasedAt().orElseThrow();
        entity.recordRelease(PreciseTimestamp.from(releasedAt));
    }
}
