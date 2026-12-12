package com.patientportal.config;

import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.policy.VisitSchedulingPolicy;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.service.AppointmentValidationService;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.repository.WorkingScheduleRepository;
import com.patientportal.domain.resource.service.ResourceAvailabilityService;
import com.patientportal.domain.staff.repository.StaffRepository;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class DomainServiceConfig {

    @Bean
    public Clock clinicClock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public ClinicSchedulingPolicy clinicSchedulingPolicy() {
        return new ClinicSchedulingPolicy();
    }

    @Bean
    public VisitSchedulingPolicy visitSchedulingPolicy() {
        return new VisitSchedulingPolicy();
    }

    @Bean
    public ResourceAvailabilityService resourceAvailabilityService(
            StaffRepository staff, FacilityRepository facilities, RoomRepository rooms,
            WorkingScheduleRepository schedules, ResourceReservationRepository reservations,
            ClinicSchedulingPolicy clinicPolicy, Clock clock
    ) {
        return new ResourceAvailabilityService(staff, facilities, rooms, schedules, reservations, clinicPolicy, clock);
    }

    @Bean
    public AppointmentValidationService appointmentValidationService(
            PatientRepository patientRepository,
            AppointmentRepository appointmentRepository,
            ClinicSchedulingPolicy schedulingPolicy
    ) {
        return new AppointmentValidationService(
                patientRepository,
                appointmentRepository,
                schedulingPolicy
        );
    }
}
