package com.patientportal.application.appointment;

import com.patientportal.domain.appointment.model.AppointmentPreferences;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.policy.VisitSchedulingPolicy;
import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.model.Room;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.service.ResourceAvailabilityService;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static com.patientportal.domain.appointment.model.ResourceType.DOCTOR;
import static com.patientportal.domain.appointment.model.ResourceType.FACILITY;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SlotGenerationServiceTest {
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);
    private static final LocalDateTime NOW = MONDAY.atTime(8, 59);
    private static final Facility MAIN = Facility.create("facility-a", "Main clinic");
    private static final Facility ANNEX = Facility.create("facility-b", "Annex clinic");

    private final StaffRepository staff = mock(StaffRepository.class);
    private final FacilityRepository facilities = mock(FacilityRepository.class);
    private final RoomRepository rooms = mock(RoomRepository.class);
    private final ResourceAvailabilityService availability = mock(ResourceAvailabilityService.class);
    private final SlotGenerationService service = new SlotGenerationService(
            new VisitSchedulingPolicy(), new ClinicSchedulingPolicy(), availability, staff, facilities, rooms);

    @BeforeEach
    void discoverAvailableResources() {
        when(facilities.findActive()).thenReturn(List.of(ANNEX, MAIN));
        when(rooms.findActiveByFacilityId(MAIN.getFacilityId()))
                .thenReturn(List.of(Room.create("room-a2", "Second room", MAIN), Room.create("room-a1", "First room", MAIN)));
        when(rooms.findActiveByFacilityId(ANNEX.getFacilityId())).thenReturn(List.of(Room.create("room-b", "Annex room", ANNEX)));
        when(staff.findActiveByType(StaffType.DOCTOR)).thenReturn(List.of(
                member("doctor-b", StaffType.DOCTOR), member("doctor-a", StaffType.DOCTOR)));
        when(staff.findActiveByType(StaffType.NURSE)).thenReturn(List.of(
                member("nurse-b", StaffType.NURSE), member("nurse-a", StaffType.NURSE)));
        when(availability.isAvailable(any(), any())).thenReturn(true);
    }

    @ParameterizedTest
    @CsvSource({"CONSULTATION,30,doctor-a,", "FOLLOW_UP,15,doctor-a,", "LAB,15,,nurse-a",
            "IMMUNIZATION,15,,nurse-a", "PROCEDURE,45,doctor-a,nurse-a"})
    void usesTheVisitRuleAndOnlyDiscoversRequiredClinicians(VisitType type, int minutes, String doctor, String nurse) {
        AppointmentProposal first = generate(type, null, 1).getFirst();

        assertThat(first.timeSlot().startTime()).isEqualTo(MONDAY.atTime(9, 0));
        assertThat(first.timeSlot().duration()).isEqualTo(Duration.ofMinutes(minutes));
        assertThat(first.facilityId()).isEqualTo("facility-a");
        assertThat(first.roomId()).isEqualTo("room-a1");
        assertThat(first.doctorId()).isEqualTo(doctor);
        assertThat(first.nurseId()).isEqualTo(nurse);
        if (doctor == null) {
            verify(staff, never()).findActiveByType(StaffType.DOCTOR);
        }
        if (nurse == null) {
            verify(staff, never()).findActiveByType(StaffType.NURSE);
        }
    }

    @Test
    void excludesEveryAllocationOverlappingAHoldAndKeepsAdjacentSlots() {
        var held = new TimeSlot(MONDAY.atTime(9, 15), MONDAY.atTime(9, 45));

        var candidates = service.generateAvoidingPatientSlots(
                VisitType.LAB, null, NOW, MONDAY, MONDAY, 8, null, List.of(held), false);

        assertThat(candidates).noneMatch(candidate -> candidate.timeSlot().overlaps(held));
        assertThat(candidates).anyMatch(candidate -> candidate.timeSlot().endTime().equals(held.startTime()));
        assertThat(candidates).anyMatch(candidate -> candidate.timeSlot().startTime().equals(held.endTime()));
    }

    @Test
    void ranksPreferencesBeforeTheLimitEvenWhenAMatchStartsOnALaterDay() {
        LocalDate tuesday = MONDAY.plusDays(1);
        AppointmentPreferences preferences = new AppointmentPreferences(
                "doctor-b", "facility-b", tuesday, LocalTime.of(14, 0), LocalTime.of(14, 30));

        AppointmentProposal best = service.generate(VisitType.CONSULTATION, preferences, NOW, MONDAY, tuesday, 1)
                .getFirst();

        assertThat(best.facilityId()).isEqualTo("facility-b");
        assertThat(best.roomId()).isEqualTo("room-b");
        assertThat(best.doctorId()).isEqualTo("doctor-b");
        assertThat(best.timeSlot().startTime()).isEqualTo(tuesday.atTime(14, 0));
        assertThat(best.timeSlot().endTime()).isEqualTo(tuesday.atTime(14, 30));
    }

    @Test
    void earliestRankingUsesPreferencesOnlyWithinTheSameStartAndLimitsAfterRanking() {
        LocalDate tuesday = MONDAY.plusDays(1);
        AppointmentPreferences preferences = new AppointmentPreferences(
                "doctor-b", "facility-b", tuesday, LocalTime.of(14, 0), LocalTime.of(14, 30));

        AppointmentProposal best = service.generateEarliest(VisitType.CONSULTATION, preferences, NOW, MONDAY, tuesday, 1)
                .getFirst();

        assertThat(best.timeSlot().startTime()).isEqualTo(MONDAY.atTime(9, 0));
        assertThat(best.facilityId()).isEqualTo("facility-b");
        assertThat(best.doctorId()).isEqualTo("doctor-b");
        assertThat(service.generateEarliest(VisitType.CONSULTATION, null, NOW, MONDAY, tuesday, 1).getFirst()
                .facilityId()).isEqualTo("facility-a");
    }

    @Test
    void ranksFacilityBeforeDoctorAndDoctorBeforeDate() {
        LocalDate tuesday = MONDAY.plusDays(1);
        var preferredDoctor = new ResourceReference(DOCTOR, "doctor-b");
        when(availability.isAvailable(any(), any())).thenAnswer(invocation -> {
            ResourceReference resource = invocation.getArgument(0);
            TimeSlot slot = invocation.getArgument(1);
            if (resource.equals(new ResourceReference(FACILITY, "facility-b"))) {
                return slot.startTime().toLocalDate().equals(tuesday);
            }
            return !resource.equals(preferredDoctor) || slot.startTime().toLocalDate().equals(MONDAY);
        });

        AppointmentPreferences preferBoth = new AppointmentPreferences("doctor-b", "facility-b", tuesday, null, null);
        AppointmentProposal facilityFirst = service.generate(VisitType.CONSULTATION, preferBoth, NOW, MONDAY, tuesday, 1)
                .getFirst();
        assertThat(facilityFirst.facilityId()).isEqualTo("facility-b");
        assertThat(facilityFirst.doctorId()).isEqualTo("doctor-a");

        AppointmentPreferences preferDoctorAndDate = new AppointmentPreferences("doctor-b", null, tuesday, null, null);
        AppointmentProposal doctorFirst = service.generate(
                VisitType.CONSULTATION, preferDoctorAndDate, NOW, MONDAY, tuesday, 1).getFirst();
        assertThat(doctorFirst.doctorId()).isEqualTo("doctor-b");
        assertThat(doctorFirst.timeSlot().startTime().toLocalDate()).isEqualTo(MONDAY);
    }

    @ParameterizedTest
    @CsvSource({"10:00,,10:00", ",10:00,09:00", "09:05,10:00,09:15", "09:05,09:40,09:00"})
    void ranksWholeSlotTimeMatchesIncludingOneSidedBounds(String start, String end, LocalTime expectedStart) {
        AppointmentPreferences preferences = new AppointmentPreferences(null, null, null,
                start == null ? null : LocalTime.parse(start), end == null ? null : LocalTime.parse(end));

        assertThat(generate(VisitType.CONSULTATION, preferences, 1).getFirst().timeSlot().startTime().toLocalTime())
                .isEqualTo(expectedStart);
    }

    @Test
    void fallsBackAndReturnsOneDeterministicOptionPerFacilityAndStart() {
        AppointmentPreferences preferences = new AppointmentPreferences(
                "missing-doctor", "missing-facility", MONDAY.plusDays(3), null, null);
        List<AppointmentProposal> candidates = generate(VisitType.FOLLOW_UP, preferences, 4);

        assertThat(candidates).extracting(AppointmentProposal::roomId)
                .containsExactly("room-a1", "room-b", "room-a1", "room-b");
        assertThat(candidates).extracting(AppointmentProposal::doctorId).containsOnly("doctor-a");
        assertThat(candidates).extracting(candidate -> candidate.timeSlot().startTime())
                .containsExactly(MONDAY.atTime(9, 0), MONDAY.atTime(9, 0), MONDAY.atTime(9, 15), MONDAY.atTime(9, 15));
        verify(facilities).findActive();
        verify(rooms).findActiveByFacilityId("facility-a");
        verify(rooms).findActiveByFacilityId("facility-b");
        verify(staff).findActiveByType(StaffType.DOCTOR);
        verify(facilities, never()).save(any());
        verify(rooms, never()).save(any());
        verify(staff, never()).save(any());
    }

    @Test
    void searchesOnlyFutureSlotsOnWorkingDaysThroughClosingAndTheBookingHorizon() {
        LocalDateTime current = MONDAY.atTime(16, 15);
        List<AppointmentProposal> today = service.generate(VisitType.CONSULTATION, null, current,
                MONDAY.minusDays(1), MONDAY, 5);
        assertThat(today).extracting(candidate -> candidate.timeSlot().startTime()).containsOnly(MONDAY.atTime(16, 30));
        assertThat(today).extracting(candidate -> candidate.timeSlot().endTime()).containsOnly(MONDAY.atTime(17, 0));

        LocalDate sunday = MONDAY.minusDays(1);
        assertThat(service.generate(VisitType.LAB, null, sunday.atTime(8, 0), sunday, sunday, 5)).isEmpty();

        LocalDateTime tuesday = NOW.plusDays(1);
        LocalDate horizon = tuesday.toLocalDate().plusDays(90);
        List<AppointmentProposal> lastDay = service.generate(VisitType.LAB, null, tuesday, horizon, horizon.plusDays(1), 100);
        assertThat(lastDay).hasSize(64).allMatch(candidate -> candidate.timeSlot().startTime().toLocalDate().equals(horizon));
        assertThat(service.generate(VisitType.LAB, null, tuesday, horizon.plusDays(1), horizon.plusDays(2), 5)).isEmpty();
    }

    @Test
    void skipsUnavailableAndUnrelatedRoomsAndRequiresTheFacilitySchedule() {
        when(rooms.findActiveByFacilityId(MAIN.getFacilityId())).thenReturn(List.of(
                Room.create("room-a1", "Booked room", MAIN), Room.create("room-z", "Free room", MAIN),
                Room.create("incorrect-room", "Unexpected unrelated room", ANNEX)));
        when(availability.isAvailable(any(), any())).thenAnswer(invocation -> {
            ResourceReference resource = invocation.getArgument(0);
            return !resource.equals(new ResourceReference(ROOM, "room-a1"))
                    && !resource.equals(new ResourceReference(FACILITY, "facility-b"));
        });

        assertThat(generate(VisitType.LAB, null, 3)).extracting(AppointmentProposal::roomId).containsOnly("room-z");
        verify(availability, never()).isAvailable(eq(new ResourceReference(ROOM, "incorrect-room")), any());
    }

    @Test
    void returnsEmptyWhenNoRequiredResourceOrAvailableSlotExists() {
        when(staff.findActiveByType(StaffType.NURSE)).thenReturn(List.of());
        assertThat(generate(VisitType.PROCEDURE, null, 5)).isEmpty();

        when(availability.isAvailable(any(), any())).thenReturn(false);
        assertThat(generate(VisitType.CONSULTATION, null, 5)).isEmpty();
    }

    @Test
    void rejectsInvalidSearchAndMissingRequiredInputs() {
        assertThatThrownBy(() -> service.generate(null, null, NOW, MONDAY, MONDAY, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.generate(VisitType.LAB, null, null, MONDAY, MONDAY, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.generate(VisitType.LAB, null, NOW, null, MONDAY, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.generate(VisitType.LAB, null, NOW, MONDAY, null, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.generate(VisitType.LAB, null, NOW, MONDAY, MONDAY.minusDays(1), 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> generate(VisitType.LAB, null, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    private List<AppointmentProposal> generate(VisitType type, AppointmentPreferences preferences, int limit) {
        return service.generate(type, preferences, NOW, MONDAY, MONDAY, limit);
    }

    private static Staff member(String id, StaffType type) {
        return new Staff(id, "Synthetic clinician", id + "@example.test", type);
    }
}
