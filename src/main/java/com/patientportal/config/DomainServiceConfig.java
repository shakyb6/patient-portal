package com.patientportal.config;

import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.service.AppointmentValidationService;
import com.patientportal.domain.patient.repository.PatientRepository;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DomainServiceConfig {

    @Bean
    public ClinicSchedulingPolicy clinicSchedulingPolicy() {
        return new ClinicSchedulingPolicy();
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