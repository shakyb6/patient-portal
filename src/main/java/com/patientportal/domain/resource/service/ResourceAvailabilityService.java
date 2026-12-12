package com.patientportal.domain.resource.service;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.model.WorkingPeriod;
import com.patientportal.domain.resource.model.WorkingSchedule;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.repository.WorkingScheduleRepository;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;

import java.time.LocalDate;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

public final class ResourceAvailabilityService {
    private final StaffRepository staff;
    private final FacilityRepository facilities;
    private final RoomRepository rooms;
    private final WorkingScheduleRepository schedules;
    private final ResourceReservationRepository reservations;
    private final ClinicSchedulingPolicy clinicPolicy;
    private final Clock clock;

    public ResourceAvailabilityService(
            StaffRepository staff, FacilityRepository facilities, RoomRepository rooms,
            WorkingScheduleRepository schedules, ResourceReservationRepository reservations,
            ClinicSchedulingPolicy clinicPolicy
    ) {
        this(staff, facilities, rooms, schedules, reservations, clinicPolicy, Clock.systemDefaultZone());
    }

    public ResourceAvailabilityService(
            StaffRepository staff, FacilityRepository facilities, RoomRepository rooms,
            WorkingScheduleRepository schedules, ResourceReservationRepository reservations,
            ClinicSchedulingPolicy clinicPolicy, Clock clock
    ) {
        this.staff = staff;
        this.facilities = facilities;
        this.rooms = rooms;
        this.schedules = schedules;
        this.reservations = reservations;
        this.clinicPolicy = clinicPolicy;
        this.clock = clock;
    }

    public boolean isAvailable(ResourceReference resource, TimeSlot slot) {
        return isAvailable(resource, slot, clock.instant(), null);
    }

    public boolean isAvailable(ResourceReference resource, TimeSlot slot, Instant now, String ownHoldId) {
        if (resource == null || slot == null) {
            throw new IllegalArgumentException("Resource and time slot are required");
        }
        if (!isDuringClinicHours(slot) || !isActive(resource)) {
            return false;
        }
        if (schedules.findByResource(resource).filter(schedule -> covers(schedule, slot)).isEmpty()) {
            return false;
        }

        return resource.resourceType() == ResourceType.FACILITY
                || reservations.findActiveByResource(resource).stream()
                .filter(reservation -> reservation.blocks(now) && !reservation.getReservationId().equals(ownHoldId))
                .noneMatch(reservation -> slot.overlaps(reservation.getTimeSlot()));
    }

    private boolean isDuringClinicHours(TimeSlot slot) {
        LocalDate startDate = slot.startTime().toLocalDate();
        return startDate.equals(slot.endTime().toLocalDate())
                && clinicPolicy.isWorkingDay(startDate)
                && clinicPolicy.isWithinWorkingHours(slot.startTime().toLocalTime(), slot.endTime().toLocalTime());
    }

    private boolean isActive(ResourceReference resource) {
        String id = resource.resourceId();
        return switch (resource.resourceType()) {
            case DOCTOR -> isActiveStaff(id, StaffType.DOCTOR);
            case NURSE -> isActiveStaff(id, StaffType.NURSE);
            case ROOM -> rooms.findById(id)
                    .filter(room -> room.isActive() && isActiveFacility(room.getFacilityId()))
                    .isPresent();
            case FACILITY -> isActiveFacility(id);
        };
    }

    private boolean isActiveStaff(String id, StaffType type) {
        return staff.findById(id).filter(member -> member.isActive() && member.getStaffType() == type).isPresent();
    }

    private boolean isActiveFacility(String id) {
        return facilities.findById(id).filter(Facility::isActive).isPresent();
    }

    private static boolean covers(WorkingSchedule schedule, TimeSlot slot) {
        List<WorkingPeriod> periods = schedule.getPeriods().stream()
                .filter(period -> period.day() == slot.startTime().getDayOfWeek())
                .sorted(Comparator.comparing(WorkingPeriod::startTime))
                .toList();
        LocalTime coveredUntil = slot.startTime().toLocalTime();
        LocalTime end = slot.endTime().toLocalTime();
        for (WorkingPeriod period : periods) {
            if (period.startTime().isAfter(coveredUntil)) {
                return false;
            }
            if (period.endTime().isAfter(coveredUntil)) {
                coveredUntil = period.endTime();
            }
            if (!coveredUntil.isBefore(end)) {
                return true;
            }
        }
        return false;
    }
}
