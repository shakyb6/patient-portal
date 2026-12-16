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
        List<ValidationError> errors = new ArrayList<>(validateClinicalInput(appointment).errors());

        validatePreferences(
                appointment.getPreferences(), errors, currentTime
        );

        validateInformationConfirmation(
                appointment.getTriageConsent(), errors
        );

        return new ValidationResult(errors);
    }

    public static ValidationResult validateClinicalInput(Appointment appointment) {
        List<ValidationError> errors = new ArrayList<>();
        AppointmentIntake intake = appointment.getIntake();
        validateIntake(intake, errors);
        validateClinicalContext(appointment.getClinicalContext(),
                intake != null && intake.visitType() != null && intake.visitType().usesMlTriage(), errors);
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
            boolean required,
            List<ValidationError> errors
    ) {
        if (clinicalContext == null) {
            if (required) {
                errors.add(new ValidationError(
                        "clinicalContext",
                        "Clinical context is required"
                ));
            }
            return;
        }

        if (required && clinicalContext.age() == null) {
            errors.add(new ValidationError(
                    "age",
                    "Age is required"
            ));
        }

        if (required && clinicalContext.takingMedication() == null) {
            errors.add(new ValidationError(
                    "takingMedication",
                    "Medication status is required"
            ));
        }

        List<String> medications = clinicalContext.currentMedications();
        if (Boolean.FALSE.equals(clinicalContext.takingMedication()) && medications != null && !medications.isEmpty()) {
            errors.add(new ValidationError("currentMedications", "Medication information is contradictory"));
        } else if (Boolean.TRUE.equals(clinicalContext.takingMedication()) && (medications == null || medications.isEmpty())) {
            errors.add(new ValidationError("currentMedications", "Current medications must be specified"));
        } else {
            validateClinicalList("currentMedications", medications, errors);
        }
        validateClinicalList("chronicConditions", clinicalContext.chronicConditions(), errors);
        validateClinicalList("allergies", clinicalContext.allergies(), errors);
    }

    private static void validateClinicalList(String field, List<String> values, List<ValidationError> errors) {
        if (values != null && values.stream().anyMatch(AppointmentValidator::isBlank)) {
            errors.add(new ValidationError(field, "List entries must contain text"));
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

    private static void validateInformationConfirmation(
            TriageConsent triageConsent,
            List<ValidationError> errors
    ) {
        if (triageConsent == null
                || !Boolean.TRUE.equals(triageConsent.informationConfirmed())) {

            errors.add(new ValidationError(
                    "triageConsent",
                    "Information confirmation is required"
            ));
        }
    }

    private static boolean isBlank(String value) {
        // Match Python str.strip(), including Unicode space characters and U+0085.
        return value == null || value.codePoints().allMatch(codePoint ->
                Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint) || codePoint == 0x85);
    }
}
