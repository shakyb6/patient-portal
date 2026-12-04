package com.patientportal.domain.appointment.service;

import com.patientportal.domain.appointment.model.*;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AppointmentValidationService {

    private static final int MAX_BOOKING_DAYS = 90;

    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;

    private final ClinicSchedulingPolicy schedulingPolicy;

    public AppointmentValidationService(
            PatientRepository patientRepository,
            AppointmentRepository appointmentRepository,
            ClinicSchedulingPolicy schedulingPolicy
    ) {
        this.patientRepository = patientRepository;
        this.appointmentRepository = appointmentRepository;
        this.schedulingPolicy = schedulingPolicy;
    }

    public ValidationResult validate(
            Appointment appointment,
            LocalDateTime currentTime
    ) {
        List<ValidationError> errors = new ArrayList<>();

        validatePatient(appointment, errors);

        validateBookingWindow(
                appointment.getPreferences(),
                currentTime,
                errors
        );

        validateWorkingHours(
                appointment.getPreferences(),
                errors
        );

        return new ValidationResult(errors);
    }

    private void validatePatient(
            Appointment appointment,
            List<ValidationError> errors
    ) {
        Patient patient = patientRepository
                .findById(appointment.getPatientId())
                .orElse(null);

        if (patient == null) {
            errors.add(new ValidationError(
                    "patientId",
                    "Patient does not exist"
            ));
            return;
        }

        validateContactInformation(patient, errors);
    }

    private void validateContactInformation(
            Patient patient,
            List<ValidationError> errors
    ) {
        String email = patient.getEmail();
        String phoneNumber = patient.getPhoneNumber();

        if (email == null
                || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {

            errors.add(new ValidationError(
                    "email",
                    "Valid patient email is required"
            ));
        }

        if (phoneNumber == null
                || !phoneNumber.matches("\\d{10}")) {

            errors.add(new ValidationError(
                    "phoneNumber",
                    "Valid patient phone number is required"
            ));
        }
    }

    private void validateBookingWindow(
            AppointmentPreferences preferences,
            LocalDateTime currentTime,
            List<ValidationError> errors
    ) {
        if (preferences == null
                || preferences.preferredDate() == null) {
            return;
        }

        int maxBookingDays =
                schedulingPolicy.getMaxBookingDays();

        if (preferences.preferredDate().isAfter(
                currentTime.toLocalDate()
                        .plusDays(maxBookingDays))) {

            errors.add(new ValidationError(
                    "preferredDate",
                    "Appointments cannot be booked more than "
                            + maxBookingDays + " days in advance"
            ));
        }
    }

    public ValidationResult validatePatientOverlap(
            Appointment appointment,
            TimeSlot requestedSlot
    ) {
        List<ValidationError> errors = new ArrayList<>();

        List<Appointment> patientAppointments =
                appointmentRepository.findByPatientId(
                        appointment.getPatientId()
                );

        for (Appointment existing : patientAppointments) {

            if (existing.getAppointmentId()
                    .equals(appointment.getAppointmentId())) {
                continue;
            }

            if (existing.getStatus()
                    != AppointmentStatus.CONFIRMED) {
                continue;
            }

            if (existing.getProposal() == null) {
                continue;
            }

            TimeSlot existingSlot =
                    existing.getProposal().timeSlot();

            if (requestedSlot.overlaps(existingSlot)) {

                errors.add(new ValidationError(
                        "timeSlot",
                        "Patient already has an overlapping appointment"
                ));

                break;
            }
        }

        return new ValidationResult(errors);
    }

    private void validateWorkingHours(
            AppointmentPreferences preferences,
            List<ValidationError> errors
    ) {
        if (preferences == null) {
            return;
        }

        if (preferences.preferredDate() != null
                && !schedulingPolicy.isWorkingDay(
                preferences.preferredDate())) {

            errors.add(new ValidationError(
                    "preferredDate",
                    "Clinic is closed on the preferred date"
            ));
        }

        if (preferences.preferredStartTime() != null
                && preferences.preferredEndTime() != null
                && !schedulingPolicy.isWithinWorkingHours(
                preferences.preferredStartTime(),
                preferences.preferredEndTime())) {

            errors.add(new ValidationError(
                    "preferredTime",
                    "Preferred time must be within clinic working hours"
            ));
        }
    }


}