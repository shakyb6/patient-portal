package com.patientportal.domain.appointment.validation;

import com.patientportal.domain.appointment.model.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class AppointmentValidator {

    private AppointmentValidator() {
    }

    public static ValidationResult validate(
            Appointment appointment,
            LocalDateTime currentTime
    ) {
        List<ValidationError> errors = new ArrayList<>();

        validateIntake(
                appointment.getIntake(), errors
        );

        validateClinicalContext(
                appointment.getClinicalContext(), errors
        );

        validatePreferences(
                appointment.getPreferences(), errors, currentTime
        );

        validateResourceRequirements(
                appointment.getResourceRequirements(), errors
        );

        validateConsent(
                appointment.getTriageConsent(), errors
        );

        return new ValidationResult(errors);
    }

    private static void validateIntake(
            AppointmentIntake intake,
            List<ValidationError> errors
    ) {
        if (intake == null) {
            errors.add(new ValidationError(
                    "intake",
                    "Appointment intake is required"
            ));
            return;
        }

        if (intake.visitType() == null) {
            errors.add(new ValidationError(
                    "visitType",
                    "Visit type is required"
            ));
        }

        if (isBlank(intake.reasonForVisit())) {
            errors.add(new ValidationError(
                    "reasonForVisit",
                    "Reason for visit is required"
            ));
        }
    }

    private static void validateClinicalContext(
            ClinicalContext clinicalContext,
            List<ValidationError> errors
    ) {
        if (clinicalContext == null) {
            errors.add(new ValidationError(
                    "clinicalContext",
                    "Clinical context is required"
            ));
            return;
        }

        if (clinicalContext.age() == null) {
            errors.add(new ValidationError(
                    "age",
                    "Age is required"
            ));
        }

        if (clinicalContext.takingMedication() == null) {
            errors.add(new ValidationError(
                    "takingMedication",
                    "Medication status is required"
            ));
        }

        List<String> medications =
                clinicalContext.currentMedications();

        if (Boolean.FALSE.equals(
                clinicalContext.takingMedication())
                && medications != null
                && !medications.isEmpty()) {

            errors.add(new ValidationError(
                    "currentMedications",
                    "Medication information is contradictory"
            ));
        }

        if (Boolean.TRUE.equals(
                clinicalContext.takingMedication())
                && (medications == null
                || medications.isEmpty())) {

            errors.add(new ValidationError(
                    "currentMedications",
                    "Current medications must be specified"
            ));
        }
    }

    private static void validatePreferences(
            AppointmentPreferences preferences,
            List<ValidationError> errors,
            LocalDateTime currentTime
    ) {
        if (preferences == null) {
            errors.add(new ValidationError(
                    "preferences",
                    "Appointment preferences are required"
            ));
            return;
        }

        if (preferences.preferredDate() == null) {
            errors.add(new ValidationError(
                    "preferredDate",
                    "Preferred date is required"
            ));
        }

        if (preferences.preferredStartTime() == null) {
            errors.add(new ValidationError(
                    "preferredStartTime",
                    "Preferred start time is required"
            ));
        }

        if (preferences.preferredEndTime() == null) {
            errors.add(new ValidationError(
                    "preferredEndTime",
                    "Preferred end time is required"
            ));
        }

        if (preferences.preferredDate() != null
                && preferences.preferredStartTime() != null) {

            LocalDateTime preferredStart =
                    preferences.preferredDate().atTime(
                            preferences.preferredStartTime()
                    );

            if (!preferredStart.isAfter(currentTime)) {
                errors.add(new ValidationError(
                        "preferredDate",
                        "Preferred time must be in the future"
                ));
            }
        }
    }

    private static void validateResourceRequirements(
            ResourceRequirements resourceRequirements,
            List<ValidationError> errors
    ) {
        if (resourceRequirements == null
                || resourceRequirements.requiredResources() == null
                || resourceRequirements.requiredResources().isEmpty()) {

            errors.add(new ValidationError(
                    "resourceRequirements",
                    "At least one resource must be requested"
            ));
        }
    }

    private static void validateConsent(
            TriageConsent triageConsent,
            List<ValidationError> errors
    ) {
        if (triageConsent == null
                || !triageConsent.isComplete()) {

            errors.add(new ValidationError(
                    "triageConsent",
                    "Triage consent and information confirmation are required"
            ));
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}