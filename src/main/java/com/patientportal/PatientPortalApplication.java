
package com.patientportal;

import com.patientportal.application.identity.AccountProvisioningService;
import com.patientportal.domain.appointment.model.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;


@SpringBootApplication
public class PatientPortalApplication {

    public static void main(String[] args) {
        SpringApplication.run(PatientPortalApplication.class, args);
    }

    @Bean
    CommandLineRunner initializeAccounts(
            AccountProvisioningService provisioningService) {

        return args -> {
            System.out.println("Initializing demo accounts...");

            provisioningService.createPatientAccount(
                    "A101", "P101", "asha@example.com", "Patient@123");

            provisioningService.createPatientAccount(
                    "A104", "P102", "rahul@example.com", "Rahul@123");

            provisioningService.createStaffAccount(
                    "A102", "S101", "john@clinic.com", "Staff@123");

            provisioningService.createStaffAccount(
                    "A103", "S102", "admin@clinic.com", "Admin@123");

            System.out.println("Demo accounts initialized.");

            LocalDateTime now = LocalDateTime.now();

            Appointment appointment = Appointment.createDraft(
                    "APT101",
                    "P101",
                    now
            );

            AppointmentIntake intake = new AppointmentIntake(
                    VisitType.CONSULTATION,
                    "Routine health consultation",
                    "Mild headache",
                    "2 days"
            );

            ClinicalContext clinicalContext = new ClinicalContext(
                    30,
                    false,
                    List.of(),
                    false,
                    List.of(),
                    List.of()
            );

            AppointmentPreferences preferences = new AppointmentPreferences(
                    "DOC101",
                    "FAC101",
                    now.toLocalDate().plusDays(1),
                    java.time.LocalTime.of(10, 0),
                    java.time.LocalTime.of(12, 0)
            );

            ResourceRequirements resourceRequirements =
                    new ResourceRequirements(
                            Set.of(
                                    ResourceType.DOCTOR,
                                    ResourceType.NURSE,
                                    ResourceType.ROOM,
                                    ResourceType.FACILITY
                            )
                    );

            TriageConsent consent = new TriageConsent(
                    true,
                    true
            );

// Update draft
            appointment.updateDraft(
                    intake,
                    clinicalContext,
                    preferences,
                    resourceRequirements,
                    consent,
                    now
            );

// Submit appointment
            appointment.submit("REQ101", now);

// Simulate successful external validation
            ValidationResult externalResult =
                    new ValidationResult(List.of());

// Complete validation
            appointment.markValidated(externalResult, now);

// Start triage
            appointment.startTriage(now);

// Simulate successful triage outcome
            appointment.markReadyForProposal(now);

            System.out.println(appointment.getStatus());


            TimeSlot timeSlot = new TimeSlot(
                    now.plusHours(2),
                    now.plusHours(2).plusMinutes(30)
            );

            AppointmentProposal proposal = new AppointmentProposal(
                    timeSlot,
                    "DOC101",
                    "NUR101",
                    "ROOM101",
                    "FAC101"
            );

            appointment.proposeAppointment(proposal, now);

            System.out.println(appointment.getStatus());

            appointment.rejectProposal(now);

            System.out.println(appointment.getStatus());

            appointment.requestAnotherProposal(now);

            System.out.println(appointment.getStatus());
            System.out.println(appointment.getProposal());

            AppointmentProposal newProposal = new AppointmentProposal(
                    new TimeSlot(
                            now.plusHours(3),
                            now.plusHours(3).plusMinutes(30)
                    ),
                    "DOC102",
                    "NUR101",
                    "ROOM102",
                    "FAC101"
            );

            appointment.proposeAppointment(newProposal, now);
            appointment.acceptProposal(now);

            System.out.println(appointment.getStatus());

            LocalDateTime currentTime = LocalDateTime.now();

            appointment.confirm(
                    "APPT-2026-001",
                    "RES101",
                    currentTime
            );

            System.out.println(appointment.getStatus());
            System.out.println(appointment.getAppointmentNumber());
            System.out.println(appointment.getReservationId());
            System.out.println(appointment.getConfirmedAt());




        };
    }
}
