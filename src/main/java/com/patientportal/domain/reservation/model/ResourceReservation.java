package com.patientportal.domain.reservation.model;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.appointment.model.TimeSlot;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

public final class ResourceReservation {
    private final String reservationId;
    private final String appointmentId;
    private final TimeSlot timeSlot;
    private final Map<ResourceType, String> resourceIds;
    private final LocalDateTime reservedAt;
    private final LocalDateTime releasedAt;

    private ResourceReservation(
            String reservationId, String appointmentId, TimeSlot timeSlot,
            Map<ResourceType, String> resourceIds, LocalDateTime reservedAt, LocalDateTime releasedAt
    ) {
        this.reservationId = reservationId;
        this.appointmentId = appointmentId;
        this.timeSlot = timeSlot;
        this.resourceIds = resourceIds;
        this.reservedAt = reservedAt;
        this.releasedAt = releasedAt;
    }

    public static ResourceReservation reserve(
            String reservationId, String appointmentId, TimeSlot timeSlot,
            Map<ResourceType, String> resourceIds, LocalDateTime reservedAt
    ) {
        return restore(reservationId, appointmentId, timeSlot, resourceIds, reservedAt, null);
    }

    public static ResourceReservation restore(
            String reservationId, String appointmentId, TimeSlot timeSlot,
            Map<ResourceType, String> resourceIds, LocalDateTime reservedAt, LocalDateTime releasedAt
    ) {
        if (reservationId == null || reservationId.isBlank()) {
            throw new IllegalArgumentException("Reservation ID is required");
        }
        if (appointmentId == null || appointmentId.isBlank()) {
            throw new IllegalArgumentException("Appointment ID is required");
        }
        if (timeSlot == null || reservedAt == null) {
            throw new IllegalArgumentException("Time slot and reservation timestamp are required");
        }
        if (!timeSlot.isFuture(reservedAt)) {
            throw new IllegalArgumentException("Reservation must be made before the time slot starts");
        }
        if (resourceIds == null || resourceIds.isEmpty()) {
            throw new IllegalArgumentException("At least one resource is required");
        }
        resourceIds.forEach((type, id) -> {
            if (type == null || id == null || id.isBlank()) {
                throw new IllegalArgumentException("Each allocation requires a resource type and ID");
            }
        });
        if (releasedAt != null) {
            validateReleaseTime(reservedAt, releasedAt);
        }
        return new ResourceReservation(reservationId, appointmentId, timeSlot,
                Map.copyOf(resourceIds), reservedAt, releasedAt);
    }

    public ResourceReservation release(LocalDateTime releasedAt) {
        if (this.releasedAt != null) {
            throw new IllegalStateException("Reservation has already been released");
        }
        validateReleaseTime(reservedAt, releasedAt);
        return new ResourceReservation(reservationId, appointmentId, timeSlot, resourceIds, reservedAt, releasedAt);
    }

    private static void validateReleaseTime(LocalDateTime reservedAt, LocalDateTime releasedAt) {
        if (releasedAt == null || releasedAt.isBefore(reservedAt)) {
            throw new IllegalArgumentException("Release timestamp must be at or after the reservation timestamp");
        }
    }

    public String getReservationId() {
        return reservationId;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    public Map<ResourceType, String> getResourceIds() {
        return resourceIds;
    }

    public LocalDateTime getReservedAt() {
        return reservedAt;
    }

    public Optional<LocalDateTime> getReleasedAt() {
        return Optional.ofNullable(releasedAt);
    }

    public ResourceReservationStatus getStatus() {
        return releasedAt == null ? ResourceReservationStatus.RESERVED : ResourceReservationStatus.RELEASED;
    }
}
