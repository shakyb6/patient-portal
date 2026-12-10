package com.patientportal.domain.resource.service;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.reservation.model.ResourceReservation;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.model.Room;
import com.patientportal.domain.resource.model.WorkingPeriod;
import com.patientportal.domain.resource.model.WorkingSchedule;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.repository.WorkingScheduleRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.patientportal.domain.appointment.model.ResourceType.FACILITY;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.TUESDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ResourceAvailabilityServiceTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 7);
    private static final TimeSlot SLOT = slot(9, 12);
    private static final Facility FACILITY_ENTRY = Facility.create("facility", "Demo facility");
    private static final ResourceReference FACILITY_REF = new ResourceReference(FACILITY, "facility");
    private static final ResourceReference ROOM_REF = new ResourceReference(ROOM, "resource");

    private final StaffRepository staff = mock(StaffRepository.class);
    private final FacilityRepository facilities = mock(FacilityRepository.class);
    private final RoomRepository rooms = mock(RoomRepository.class);
    private final WorkingScheduleRepository schedules = mock(WorkingScheduleRepository.class);
    private final ResourceReservationRepository reservations = mock(ResourceReservationRepository.class);
    private final ResourceAvailabilityService service = new ResourceAvailabilityService(
            staff, facilities, rooms, schedules, reservations, new ClinicSchedulingPolicy());

    @ParameterizedTest
    @EnumSource(ResourceType.class)
    void acceptsExactWorkingPeriodBoundariesForAllResourceTypes(ResourceType type) {
        ResourceReference resource = activeResource(type);
        setPeriods(resource, period(MONDAY, 9, 12));

        assertThat(service.isAvailable(resource, SLOT)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(ResourceType.class)
    void rejectsMissingResources(ResourceType type) {
        assertThat(service.isAvailable(new ResourceReference(type, "missing"), SLOT)).isFalse();
        verifyNoInteractions(schedules, reservations);
    }

    @ParameterizedTest
    @EnumSource(ResourceType.class)
    void rejectsInactiveResources(ResourceType type) {
        ResourceReference resource = new ResourceReference(type, "resource");
        switch (type) {
            case DOCTOR, NURSE -> {
                Staff member = clinician(type == ResourceType.DOCTOR ? StaffType.DOCTOR : StaffType.NURSE);
                member.deactivate();
                when(staff.findById("resource")).thenReturn(Optional.of(member));
            }
            case FACILITY -> when(facilities.findById("resource"))
                    .thenReturn(Optional.of(Facility.create("resource", "Demo facility").deactivate()));
            case ROOM -> when(rooms.findById("resource"))
                    .thenReturn(Optional.of(Room.create("resource", "Demo room", FACILITY_ENTRY).deactivate()));
        }

        assertThat(service.isAvailable(resource, SLOT)).isFalse();
        verifyNoInteractions(schedules, reservations);
    }

    @Test
    void rejectsMismatchedClinicianType() {
        when(staff.findById("resource")).thenReturn(Optional.of(clinician(StaffType.NURSE)));

        assertThat(service.isAvailable(new ResourceReference(ResourceType.DOCTOR, "resource"), SLOT)).isFalse();
        verifyNoInteractions(schedules, reservations);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rejectsRoomsWithMissingOrInactiveFacilities(boolean facilityExists) {
        when(rooms.findById(ROOM_REF.resourceId()))
                .thenReturn(Optional.of(Room.create(ROOM_REF.resourceId(), "Demo room", FACILITY_ENTRY)));
        if (facilityExists) {
            when(facilities.findById(FACILITY_REF.resourceId())).thenReturn(Optional.of(FACILITY_ENTRY.deactivate()));
        }

        assertThat(service.isAvailable(ROOM_REF, SLOT)).isFalse();
        verifyNoInteractions(schedules, reservations);
    }

    @Test
    void rejectsMissingInputs() {
        assertThatThrownBy(() -> service.isAvailable(null, SLOT)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.isAvailable(FACILITY_REF, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsAdjacentPeriodsEvenIfStoredOutOfOrder() {
        ResourceReference resource = activeResource(ROOM);
        setPeriods(resource, period(MONDAY, 10, 12), period(MONDAY, 9, 10));

        assertThat(service.isAvailable(resource, SLOT)).isTrue();
    }

    @Test
    void rejectsGapsBetweenPeriodsButAcceptsSlotsWithinEachShift() {
        ResourceReference resource = activeResource(ROOM);
        setPeriods(resource, period(MONDAY, 9, 10), period(MONDAY, 11, 12));

        assertThat(service.isAvailable(resource, SLOT)).isFalse();
        assertThat(service.isAvailable(resource, slot(9, 10))).isTrue();
        assertThat(service.isAvailable(resource, slot(11, 12))).isTrue();
    }

    @Test
    void rejectsMissingEmptyAndWrongWeekdaySchedulesForFacilities() {
        ResourceReference resource = activeResource(FACILITY);
        assertThat(service.isAvailable(resource, SLOT)).isFalse();

        setPeriods(resource);
        assertThat(service.isAvailable(resource, SLOT)).isFalse();

        setPeriods(resource, period(TUESDAY, 9, 12));
        assertThat(service.isAvailable(resource, SLOT)).isFalse();
        verifyNoInteractions(reservations);
    }

    @Test
    void rejectsClinicClosureOutOfHoursAndCrossDateSlots() {
        ResourceReference resource = activeResource(ROOM);
        setPeriods(resource, period(DayOfWeek.SUNDAY, 9, 17), period(MONDAY, 8, 18));

        assertThat(service.isAvailable(resource, new TimeSlot(
                DATE.minusDays(1).atTime(9, 0), DATE.minusDays(1).atTime(12, 0)))).isFalse();
        assertThat(service.isAvailable(resource, slot(8, 10))).isFalse();
        assertThat(service.isAvailable(resource, slot(16, 18))).isFalse();
        assertThat(service.isAvailable(resource, new TimeSlot(
                DATE.atTime(16, 0), DATE.plusDays(1).atTime(10, 0)))).isFalse();
        verifyNoInteractions(reservations);
    }

    @ParameterizedTest
    @EnumSource(value = ResourceType.class, names = {"DOCTOR", "NURSE", "ROOM"})
    void rejectsNanosecondOverlapForEachExclusiveResource(ResourceType type) {
        ResourceReference resource = activeResource(type);
        setPeriods(resource, period(MONDAY, 9, 17));
        TimeSlot overlap = new TimeSlot(SLOT.endTime().minusNanos(1), SLOT.endTime().plusHours(1));
        when(reservations.findActiveByResource(resource)).thenReturn(List.of(reservation(resource, overlap)));

        assertThat(service.isAvailable(resource, SLOT)).isFalse();
    }

    @Test
    void acceptsReservationsTouchingEitherEndpoint() {
        ResourceReference resource = activeResource(ROOM);
        setPeriods(resource, period(MONDAY, 9, 17));
        when(reservations.findActiveByResource(resource)).thenReturn(List.of(
                reservation(resource, slot(8, 9)), reservation(resource, slot(12, 13))));

        assertThat(service.isAvailable(resource, SLOT)).isTrue();
    }

    @Test
    void facilitiesSkipReservationLookupButRequireFullScheduleCoverage() {
        ResourceReference resource = activeResource(FACILITY);
        setPeriods(resource, period(MONDAY, 9, 11));
        assertThat(service.isAvailable(resource, SLOT)).isFalse();

        setPeriods(resource, period(MONDAY, 9, 12));
        assertThat(service.isAvailable(resource, SLOT)).isTrue();
        verifyNoInteractions(reservations);
    }

    private ResourceReference activeResource(ResourceType type) {
        String id = "resource";
        switch (type) {
            case DOCTOR -> when(staff.findById(id)).thenReturn(Optional.of(clinician(StaffType.DOCTOR)));
            case NURSE -> when(staff.findById(id)).thenReturn(Optional.of(clinician(StaffType.NURSE)));
            case ROOM -> {
                when(rooms.findById(id)).thenReturn(Optional.of(Room.create(id, "Demo room", FACILITY_ENTRY)));
                when(facilities.findById(FACILITY_REF.resourceId())).thenReturn(Optional.of(FACILITY_ENTRY));
            }
            case FACILITY -> when(facilities.findById(id)).thenReturn(Optional.of(Facility.create(id, "Demo facility")));
        }
        return new ResourceReference(type, id);
    }

    private void setPeriods(ResourceReference resource, WorkingPeriod... periods) {
        when(schedules.findByResource(resource)).thenReturn(Optional.of(WorkingSchedule.restore(resource, List.of(periods))));
    }

    private static Staff clinician(StaffType type) {
        return new Staff("resource", "Synthetic clinician", "clinician@example.test", type);
    }

    private static WorkingPeriod period(DayOfWeek day, int start, int end) {
        return new WorkingPeriod(day, LocalTime.of(start, 0), LocalTime.of(end, 0));
    }

    private static TimeSlot slot(int start, int end) {
        return new TimeSlot(DATE.atTime(start, 0), DATE.atTime(end, 0));
    }

    private static ResourceReservation reservation(ResourceReference resource, TimeSlot slot) {
        return ResourceReservation.reserve("reservation", "appointment", slot,
                Map.of(resource.resourceType(), resource.resourceId()), slot.startTime().minusHours(1));
    }
}
