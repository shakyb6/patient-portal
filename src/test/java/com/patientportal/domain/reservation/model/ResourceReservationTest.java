package com.patientportal.domain.reservation.model;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.appointment.model.TimeSlot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static com.patientportal.domain.appointment.model.ResourceType.DOCTOR;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResourceReservationTest {
    private static final String RESERVATION_ID = "reservation-1";
    private static final String APPOINTMENT_ID = "appointment-1";
    private static final LocalDateTime RESERVED_AT = LocalDateTime.of(2026, 12, 9, 9, 0);
    private static final TimeSlot SLOT = new TimeSlot(RESERVED_AT.plusHours(1), RESERVED_AT.plusHours(2));
    private static final Map<ResourceType, String> RESOURCES = Map.of(DOCTOR, "doctor-1", ROOM, "room-1");

    @Test
    void reservesMultipleResourcesForOneAppointmentAndSlot() {
        ResourceReservation reservation = reserve(RESOURCES);

        assertBookingDetails(reservation);
        assertThat(reservation.getStatus()).isEqualTo(ResourceReservationStatus.RESERVED);
        assertThat(reservation.getReleasedAt()).isEmpty();
    }

    @Test
    void allowsOneResourceAndReservationImmediatelyBeforeTheSlot() {
        LocalDateTime justBeforeSlot = SLOT.startTime().minusNanos(1);
        ResourceReservation reservation = ResourceReservation.reserve(
                RESERVATION_ID, APPOINTMENT_ID, SLOT, Map.of(ROOM, "room-1"), justBeforeSlot);

        assertThat(reservation.getResourceIds()).containsExactlyEntriesOf(Map.of(ROOM, "room-1"));
        assertThat(reservation.getReservedAt()).isEqualTo(justBeforeSlot);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " \t")
    void rejectsInvalidReservationIds(String id) {
        assertThatThrownBy(() -> ResourceReservation.reserve(id, APPOINTMENT_ID, SLOT, RESOURCES, RESERVED_AT))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " \t")
    void rejectsInvalidAppointmentIds(String id) {
        assertThatThrownBy(() -> ResourceReservation.reserve(RESERVATION_ID, id, SLOT, RESOURCES, RESERVED_AT))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingSlot() {
        assertThatThrownBy(() -> ResourceReservation.reserve(RESERVATION_ID, APPOINTMENT_ID, null, RESOURCES, RESERVED_AT))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingReservationTimestamp() {
        assertThatThrownBy(() -> ResourceReservation.reserve(RESERVATION_ID, APPOINTMENT_ID, SLOT, RESOURCES, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void rejectsReservationsAtOrAfterSlotStart(int nanosAfterStart) {
        LocalDateTime timestamp = SLOT.startTime().plusNanos(nanosAfterStart);

        assertThatThrownBy(() -> ResourceReservation.reserve(RESERVATION_ID, APPOINTMENT_ID, SLOT, RESOURCES, timestamp))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingOrEmptyResourceAssignments() {
        assertThatThrownBy(() -> reserve(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> reserve(Map.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingResourceType() {
        Map<ResourceType, String> resources = new HashMap<>(RESOURCES);
        resources.put(null, "resource-1");

        assertThatThrownBy(() -> reserve(resources)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " \t")
    void rejectsInvalidResourceIds(String id) {
        Map<ResourceType, String> resources = new HashMap<>(RESOURCES);
        resources.put(ROOM, id);

        assertThatThrownBy(() -> reserve(resources)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void copiesAndExposesImmutableResourceAssignments() {
        Map<ResourceType, String> resources = new HashMap<>(RESOURCES);
        ResourceReservation reservation = reserve(resources);

        resources.clear();

        assertThat(reservation.getResourceIds()).isEqualTo(RESOURCES);
        assertThatThrownBy(() -> reservation.getResourceIds().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 30, 90})
    void releasesAtOrAfterReservationTimeWithoutChangingOriginal(int minutesAfterReserve) {
        ResourceReservation reservation = reserve(RESOURCES);
        LocalDateTime releaseTime = RESERVED_AT.plusMinutes(minutesAfterReserve);

        ResourceReservation released = reservation.release(releaseTime);

        assertBookingDetails(released);
        assertThat(released.getStatus()).isEqualTo(ResourceReservationStatus.RELEASED);
        assertThat(released.getReleasedAt()).contains(releaseTime);
        assertThat(reservation.getStatus()).isEqualTo(ResourceReservationStatus.RESERVED);
        assertThat(reservation.getReleasedAt()).isEmpty();
    }

    @Test
    void rejectsMissingOrEarlierReleaseTimestamp() {
        ResourceReservation reservation = reserve(RESOURCES);

        assertThatThrownBy(() -> reservation.release(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> reservation.release(RESERVED_AT.minusNanos(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(reservation.getReleasedAt()).isEmpty();
    }

    @Test
    void rejectsRepeatedReleaseAndPreservesTheFirstTimestamp() {
        ResourceReservation released = reserve(RESOURCES).release(RESERVED_AT);

        assertThatThrownBy(() -> released.release(RESERVED_AT.plusMinutes(1)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(released.getReleasedAt()).contains(RESERVED_AT);
    }

    private static ResourceReservation reserve(Map<ResourceType, String> resources) {
        return ResourceReservation.reserve(RESERVATION_ID, APPOINTMENT_ID, SLOT, resources, RESERVED_AT);
    }

    private static void assertBookingDetails(ResourceReservation reservation) {
        assertThat(reservation.getReservationId()).isEqualTo(RESERVATION_ID);
        assertThat(reservation.getAppointmentId()).isEqualTo(APPOINTMENT_ID);
        assertThat(reservation.getTimeSlot()).isEqualTo(SLOT);
        assertThat(reservation.getResourceIds()).isEqualTo(RESOURCES);
        assertThat(reservation.getReservedAt()).isEqualTo(RESERVED_AT);
    }
}
