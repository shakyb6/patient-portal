package com.patientportal.domain.reservation.model;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.appointment.model.TimeSlot;

import java.time.LocalDateTime;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

public final class ResourceReservation {
    private final String reservationId;
    private final String appointmentId;
    private final TimeSlot timeSlot;
    private final Map<ResourceType, String> resourceIds;
    private final LocalDateTime reservedAt;
    private final LocalDateTime releasedAt;
    private final Instant expiresAt;
    private final ResourceReservationStatus holdStatus;

    private ResourceReservation(
            String reservationId, String appointmentId, TimeSlot timeSlot,
            Map<ResourceType, String> resourceIds, LocalDateTime reservedAt, LocalDateTime releasedAt,
            Instant expiresAt, ResourceReservationStatus holdStatus
    ) {
        this.reservationId = reservationId;
        this.appointmentId = appointmentId;
        this.timeSlot = timeSlot;
        this.resourceIds = resourceIds;
        this.reservedAt = reservedAt;
        this.releasedAt = releasedAt;
        this.expiresAt = expiresAt;
        this.holdStatus = holdStatus;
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
                Map.copyOf(resourceIds), reservedAt, releasedAt, null, null);
    }

    public static ResourceReservation restore(
            String reservationId, String appointmentId, TimeSlot timeSlot, Map<ResourceType, String> resourceIds,
            LocalDateTime reservedAt, LocalDateTime releasedAt, Instant expiresAt, ResourceReservationStatus holdStatus
    ) {
        var original = restore(reservationId, appointmentId, timeSlot, resourceIds, reservedAt, releasedAt);
        if (expiresAt == null && holdStatus == null) {
            return original;
        }
        if (expiresAt == null || holdStatus == null
                || (releasedAt != null) != (holdStatus == ResourceReservationStatus.RELEASED)) {
            throw new IllegalArgumentException("Invalid reservation hold state");
        }
        return original.transition(holdStatus, expiresAt, releasedAt);
    }

    public static ResourceReservation hold(String id, String appointmentId, TimeSlot slot, Map<ResourceType, String> resources,
                                           LocalDateTime reservedAt, Instant now, Instant expiresAt) {
        if (!expiresAt.isAfter(now)) {
            throw new IllegalArgumentException("A hold must expire in the future");
        }
        return restore(id, appointmentId, slot, resources, reservedAt, null, expiresAt, ResourceReservationStatus.HELD);
    }

    public boolean isLiveHold(Instant now) {
        return holdStatus == ResourceReservationStatus.HELD && expiresAt.isAfter(now);
    }

    public boolean blocks(Instant now) {
        return getStatus() == ResourceReservationStatus.RESERVED || isLiveHold(now);
    }

    public ResourceReservation promote(Instant now) {
        if (!isLiveHold(now)) {
            throw new IllegalStateException("A live hold is required");
        }
        return transition(ResourceReservationStatus.RESERVED, expiresAt, null);
    }

    public ResourceReservation expire(Instant now) {
        if (holdStatus != ResourceReservationStatus.HELD || expiresAt.isAfter(now)) {
            throw new IllegalStateException("The hold has not reached its deadline");
        }
        return transition(ResourceReservationStatus.EXPIRED, expiresAt, null);
    }

    private ResourceReservation transition(ResourceReservationStatus status, Instant deadline, LocalDateTime release) {
        return new ResourceReservation(reservationId, appointmentId, timeSlot, resourceIds, reservedAt, release, deadline, status);
    }

    public ResourceReservation release(LocalDateTime releasedAt) {
        if (this.releasedAt != null || holdStatus == ResourceReservationStatus.EXPIRED) {
            throw new IllegalStateException("Reservation has already been released");
        }
        validateReleaseTime(reservedAt, releasedAt);
        return transition(holdStatus == null ? null : ResourceReservationStatus.RELEASED, expiresAt, releasedAt);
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
        return holdStatus != null ? holdStatus
                : releasedAt == null ? ResourceReservationStatus.RESERVED : ResourceReservationStatus.RELEASED;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
