package com.patientportal.domain.resource.model;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.staff.model.Staff;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class WorkingSchedule {
    private final ResourceReference resource;
    private final List<WorkingPeriod> periods;

    private WorkingSchedule(ResourceReference resource, List<WorkingPeriod> periods) {
        if (resource == null) {
            throw new IllegalArgumentException("Working schedule resource is required");
        }
        if (periods == null || periods.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Working periods must be supplied without null entries");
        }
        this.resource = resource;
        this.periods = List.copyOf(periods);
        validateNoOverlaps(this.periods);
    }

    public static WorkingSchedule restore(ResourceReference resource, List<WorkingPeriod> periods) {
        return new WorkingSchedule(resource, periods);
    }

    public static WorkingSchedule forStaff(Staff staff, List<WorkingPeriod> periods) {
        if (staff == null) {
            throw new IllegalArgumentException("Staff member is required");
        }
        ResourceType resourceType = switch (staff.getStaffType()) {
            case DOCTOR -> ResourceType.DOCTOR;
            case NURSE -> ResourceType.NURSE;
            case OFFICE_STAFF, ADMINISTRATOR ->
                    throw new IllegalArgumentException("Only doctors and nurses can have a clinical working schedule");
        };
        return new WorkingSchedule(new ResourceReference(resourceType, staff.getStaffId()), periods);
    }

    public static WorkingSchedule forRoom(Room room, List<WorkingPeriod> periods) {
        if (room == null) {
            throw new IllegalArgumentException("Room is required");
        }
        return new WorkingSchedule(new ResourceReference(ResourceType.ROOM, room.getRoomId()), periods);
    }

    public static WorkingSchedule forFacility(Facility facility, List<WorkingPeriod> periods) {
        if (facility == null) {
            throw new IllegalArgumentException("Facility is required");
        }
        return new WorkingSchedule(new ResourceReference(ResourceType.FACILITY, facility.getFacilityId()), periods);
    }

    public WorkingSchedule replacePeriods(List<WorkingPeriod> periods) {
        return new WorkingSchedule(resource, periods);
    }

    public ResourceReference getResource() {
        return resource;
    }

    public List<WorkingPeriod> getPeriods() {
        return periods;
    }

    private static void validateNoOverlaps(List<WorkingPeriod> periods) {
        List<WorkingPeriod> sortedPeriods = periods.stream()
                .sorted(Comparator.comparing(WorkingPeriod::day).thenComparing(WorkingPeriod::startTime))
                .toList();
        for (int index = 1; index < sortedPeriods.size(); index++) {
            WorkingPeriod previous = sortedPeriods.get(index - 1);
            WorkingPeriod current = sortedPeriods.get(index);
            if (previous.day() == current.day() && current.startTime().isBefore(previous.endTime())) {
                throw new IllegalArgumentException("Working periods on the same day cannot overlap");
            }
        }
    }
}
