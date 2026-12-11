package com.patientportal.infrastructure.initialization;

import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.model.Room;
import com.patientportal.domain.resource.model.WorkingPeriod;
import com.patientportal.domain.resource.model.WorkingSchedule;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.repository.WorkingScheduleRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static java.time.DayOfWeek.*;

@Component
@Profile("dev")
public class DemoResourceInitializer {
    private final Environment environment;
    private final StaffRepository staff;
    private final FacilityRepository facilities;
    private final RoomRepository rooms;
    private final WorkingScheduleRepository schedules;

    public DemoResourceInitializer(
            Environment environment, StaffRepository staff, FacilityRepository facilities,
            RoomRepository rooms, WorkingScheduleRepository schedules
    ) {
        this.environment = environment;
        this.staff = staff;
        this.facilities = facilities;
        this.rooms = rooms;
        this.schedules = schedules;
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void initialize() {
        if (!Arrays.asList(environment.getActiveProfiles()).contains("dev")) {
            return;
        }

        seedClinician(new Staff("DEMO-DOCTOR-1", "Demo Doctor One", "doctor1@example.test", StaffType.DOCTOR, "Family Medicine"),
                List.of(period(MONDAY, 9, 12), period(MONDAY, 13, 17), period(WEDNESDAY, 9, 13)));
        seedClinician(new Staff("DEMO-DOCTOR-2", "Demo Doctor Two", "doctor2@example.test", StaffType.DOCTOR, "Internal Medicine"),
                List.of(period(TUESDAY, 10, 16), period(THURSDAY, 10, 16), period(SATURDAY, 9, 12)));
        seedClinician(new Staff("DEMO-NURSE-1", "Demo Nurse One", "nurse1@example.test", StaffType.NURSE),
                List.of(period(MONDAY, 9, 17), period(WEDNESDAY, 9, 16), period(FRIDAY, 9, 13)));
        seedClinician(new Staff("DEMO-NURSE-2", "Demo Nurse Two", "nurse2@example.test", StaffType.NURSE),
                List.of(period(TUESDAY, 9, 13), period(THURSDAY, 12, 17), period(SATURDAY, 9, 13)));

        seedFacility(Facility.create("DEMO-FACILITY-1", "Demo Main Clinic"), List.of(
                period(MONDAY, 9, 17), period(TUESDAY, 9, 17), period(WEDNESDAY, 9, 17),
                period(THURSDAY, 9, 17), period(FRIDAY, 9, 17), period(SATURDAY, 9, 13)))
                .ifPresent(facility -> {
                    seedRoom(Room.create("DEMO-ROOM-1", "Demo Consultation Room", facility),
                            List.of(period(MONDAY, 9, 17), period(WEDNESDAY, 9, 13), period(SATURDAY, 9, 12)));
                    seedRoom(Room.create("DEMO-ROOM-2", "Demo Procedure Room", facility), List.of());
                });
        seedFacility(Facility.create("DEMO-FACILITY-2", "Demo Annex Clinic"), List.of(
                period(TUESDAY, 9, 17), period(THURSDAY, 9, 17), period(FRIDAY, 9, 15)))
                .ifPresent(facility -> seedRoom(Room.create("DEMO-ROOM-3", "Demo Exam Room", facility),
                        List.of(period(TUESDAY, 10, 16), period(THURSDAY, 12, 17))));
    }

    private void seedClinician(Staff fixture, List<WorkingPeriod> periods) {
        Optional<Staff> existing = staff.findById(fixture.getStaffId());
        if (existing.isPresent()) {
            existing.filter(member -> member.getStaffType() == fixture.getStaffType()
                            && member.getEmail().equalsIgnoreCase(fixture.getEmail()))
                    .ifPresent(member -> {
                        if (member.fillMissingSpecialization(fixture.getSpecialization())) {
                            staff.save(member);
                        }
                        if (member.isActive()) {
                            seedSchedule(WorkingSchedule.forStaff(member, periods));
                        }
                    });
        } else if (staff.findByEmail(fixture.getEmail()).isEmpty()) {
            staff.save(fixture);
            seedSchedule(WorkingSchedule.forStaff(fixture, periods));
        }
    }

    private Optional<Facility> seedFacility(Facility fixture, List<WorkingPeriod> periods) {
        Facility facility = facilities.findById(fixture.getFacilityId()).orElseGet(() -> {
            facilities.save(fixture);
            return fixture;
        });
        if (!facility.isActive() || !facility.getName().equals(fixture.getName())) {
            return Optional.empty();
        }
        seedSchedule(WorkingSchedule.forFacility(facility, periods));
        return Optional.of(facility);
    }

    private void seedRoom(Room fixture, List<WorkingPeriod> periods) {
        Room room = rooms.findById(fixture.getRoomId()).orElseGet(() -> {
            rooms.save(fixture);
            return fixture;
        });
        if (room.isActive() && room.getName().equals(fixture.getName())
                && room.getFacilityId().equals(fixture.getFacilityId())) {
            seedSchedule(WorkingSchedule.forRoom(room, periods));
        }
    }

    private void seedSchedule(WorkingSchedule schedule) {
        if (schedules.findByResource(schedule.getResource()).isEmpty()) {
            schedules.save(schedule);
        }
    }

    private static WorkingPeriod period(DayOfWeek day, int startHour, int endHour) {
        return new WorkingPeriod(day, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }
}
