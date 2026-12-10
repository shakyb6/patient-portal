package com.patientportal.domain.resource.model;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.TUESDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkingScheduleTest {
    private static final String SHARED_ID = "resource-1";
    private static final Facility FACILITY = Facility.create(SHARED_ID, "Main clinic");
    private static final WorkingPeriod MORNING = period(MONDAY, 9, 12);

    @ParameterizedTest
    @CsvSource({"DOCTOR, DOCTOR", "NURSE, NURSE"})
    void usesTheExistingStaffIdAndDerivesTheResourceType(StaffType staffType, ResourceType resourceType) {
        Staff staff = staff(staffType);
        WorkingSchedule schedule = WorkingSchedule.forStaff(staff, List.of(MORNING));

        assertThat(schedule.getResource()).isEqualTo(new ResourceReference(resourceType, staff.getStaffId()));
        assertThat(schedule.getPeriods()).containsExactly(MORNING);
    }

    @ParameterizedTest
    @EnumSource(value = StaffType.class, names = {"OFFICE_STAFF", "ADMINISTRATOR"})
    void rejectsNonClinicalStaff(StaffType staffType) {
        assertThatThrownBy(() -> WorkingSchedule.forStaff(staff(staffType), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void distinguishesResourcesWithTheSameIdAndAllowsEmptySchedules() {
        Room room = Room.create(SHARED_ID, "Consultation room", FACILITY);
        WorkingSchedule facilitySchedule = WorkingSchedule.forFacility(FACILITY, List.of());
        WorkingSchedule roomSchedule = WorkingSchedule.forRoom(room, List.of());
        WorkingSchedule staffSchedule = WorkingSchedule.forStaff(staff(StaffType.DOCTOR), List.of());

        assertThat(List.of(facilitySchedule.getResource(), roomSchedule.getResource(), staffSchedule.getResource()))
                .containsExactly(new ResourceReference(ResourceType.FACILITY, SHARED_ID),
                        new ResourceReference(ResourceType.ROOM, SHARED_ID),
                        new ResourceReference(ResourceType.DOCTOR, SHARED_ID))
                .doesNotHaveDuplicates();
        assertThat(facilitySchedule.getPeriods()).isEmpty();
    }

    @Test
    void keepsScheduleIdentityAcrossDeactivation() {
        Staff doctor = staff(StaffType.DOCTOR);
        WorkingSchedule schedule = WorkingSchedule.forStaff(doctor, List.of(MORNING));

        doctor.deactivate();

        assertThat(WorkingSchedule.forStaff(doctor, List.of(MORNING)).getResource()).isEqualTo(schedule.getResource());
        assertThat(schedule.getPeriods()).containsExactly(MORNING);
        assertThat(WorkingSchedule.forFacility(FACILITY.deactivate(), List.of()).getResource())
                .isEqualTo(WorkingSchedule.forFacility(FACILITY, List.of()).getResource());
    }

    @Test
    void acceptsAdjacentPeriodsSplitShiftsAndTheSameHoursOnDifferentDays() {
        WorkingPeriod adjacent = period(MONDAY, 12, 13);
        WorkingPeriod afternoon = period(MONDAY, 14, 17);
        WorkingPeriod nextDay = period(TUESDAY, 9, 12);
        List<WorkingPeriod> periods = List.of(afternoon, nextDay, MORNING, adjacent);

        assertThat(WorkingSchedule.forFacility(FACILITY, periods).getPeriods()).containsExactlyElementsOf(periods);
    }

    @Test
    void rejectsMissingResourcesAndPeriods() {
        assertThatThrownBy(() -> WorkingSchedule.forStaff(null, List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WorkingSchedule.forRoom(null, List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WorkingSchedule.forFacility(null, List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WorkingSchedule.forFacility(FACILITY, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WorkingSchedule.forFacility(FACILITY, Collections.singletonList(null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsIncompleteResourceReferencesAndWorkingPeriods() {
        LocalTime start = MORNING.startTime();
        LocalTime end = MORNING.endTime();

        assertThatThrownBy(() -> new ResourceReference(null, SHARED_ID)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ResourceReference(ResourceType.ROOM, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ResourceReference(ResourceType.ROOM, " ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WorkingPeriod(null, start, end)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WorkingPeriod(MONDAY, null, end)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WorkingPeriod(MONDAY, start, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({"9, 9", "12, 9", "22, 6"})
    void rejectsZeroLengthReversedAndOvernightPeriods(int startHour, int endHour) {
        assertThatThrownBy(() -> period(MONDAY, startHour, endHour)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({"9, 12", "8, 10", "10, 11", "9, 11", "11, 13"})
    void rejectsOverlappingAndDuplicatePeriodsRegardlessOfInputOrder(int startHour, int endHour) {
        WorkingPeriod conflicting = period(MONDAY, startHour, endHour);
        assertThatThrownBy(() -> WorkingSchedule.forFacility(FACILITY, List.of(MORNING, conflicting)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void copiesPeriodsAndValidatesReplacementWithoutMutatingTheOriginalSchedule() {
        List<WorkingPeriod> periods = new ArrayList<>(List.of(MORNING));
        WorkingSchedule original = WorkingSchedule.forFacility(FACILITY, periods);
        periods.clear();
        assertThatThrownBy(() -> original.getPeriods().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> original.replacePeriods(List.of(MORNING, MORNING)))
                .isInstanceOf(IllegalArgumentException.class);

        WorkingPeriod replacement = period(TUESDAY, 14, 17);
        WorkingSchedule updated = original.replacePeriods(List.of(replacement));

        assertThat(updated.getResource()).isEqualTo(original.getResource());
        assertThat(updated.getPeriods()).containsExactly(replacement);
        assertThat(original.getPeriods()).containsExactly(MORNING);
    }

    private static Staff staff(StaffType type) {
        return new Staff(SHARED_ID, "Synthetic clinician", "staff@example.test", type);
    }

    private static WorkingPeriod period(DayOfWeek day, int startHour, int endHour) {
        return new WorkingPeriod(day, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }
}
