package com.patientportal.presentation.dto;

import com.patientportal.application.appointment.command.UpdateAppointmentDraftCommand;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentIntake;
import com.patientportal.domain.appointment.model.AppointmentPreferences;
import com.patientportal.domain.appointment.model.ClinicalContext;
import com.patientportal.domain.appointment.model.ResourceRequirements;
import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.appointment.model.TriageConsent;
import com.patientportal.domain.appointment.model.VisitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

public record AppointmentDraftFields(
        Intake intake,
        @Valid Clinical clinicalContext,
        Preferences preferences,
        @Valid Resources resourceRequirements,
        Consent triageConsent
) {
    public UpdateAppointmentDraftCommand toCommand() {
        try {
            return new UpdateAppointmentDraftCommand(
                    intake == null ? null : intake.toDomain(),
                    clinicalContext == null ? null : clinicalContext.toDomain(),
                    preferences == null ? null : preferences.toDomain(),
                    resourceRequirements == null ? null : resourceRequirements.toDomain(),
                    triageConsent == null ? null : triageConsent.toDomain());
        } catch (IllegalArgumentException exception) {
            throw new InvalidDraftException(exception.getMessage());
        }
    }

    public static AppointmentDraftFields from(Appointment appointment) {
        return new AppointmentDraftFields(
                Intake.from(appointment.getIntake()),
                Clinical.from(appointment.getClinicalContext()),
                Preferences.from(appointment.getPreferences()),
                Resources.from(appointment.getResourceRequirements()),
                Consent.from(appointment.getTriageConsent()));
    }

    public record Intake(VisitType visitType, String reasonForVisit, String symptoms, String symptomDuration) {
        private AppointmentIntake toDomain() {
            return new AppointmentIntake(visitType, reasonForVisit, symptoms, symptomDuration);
        }

        private static Intake from(AppointmentIntake intake) {
            return intake == null ? null : new Intake(
                    intake.visitType(), intake.reasonForVisit(), intake.symptoms(), intake.symptomDuration());
        }
    }

    public record Clinical(
            Integer age,
            Boolean pregnant,
            List<@NotNull String> chronicConditions,
            Boolean takingMedication,
            List<@NotNull String> currentMedications,
            List<@NotNull String> allergies
    ) {
        private ClinicalContext toDomain() {
            return new ClinicalContext(age, pregnant, chronicConditions, takingMedication, currentMedications, allergies);
        }

        private static Clinical from(ClinicalContext clinical) {
            return clinical == null ? null : new Clinical(
                    clinical.age(), clinical.pregnant(), clinical.chronicConditions(), clinical.takingMedication(),
                    clinical.currentMedications(), clinical.allergies());
        }
    }

    public record Preferences(
            String preferredDoctorId,
            String preferredFacilityId,
            LocalDate preferredDate,
            LocalTime preferredStartTime,
            LocalTime preferredEndTime
    ) {
        private AppointmentPreferences toDomain() {
            return new AppointmentPreferences(
                    preferredDoctorId, preferredFacilityId, preferredDate, preferredStartTime, preferredEndTime);
        }

        private static Preferences from(AppointmentPreferences preferences) {
            return preferences == null ? null : new Preferences(
                    preferences.preferredDoctorId(), preferences.preferredFacilityId(), preferences.preferredDate(),
                    preferences.preferredStartTime(), preferences.preferredEndTime());
        }
    }

    public record Resources(Set<@NotNull ResourceType> requiredResources) {
        private ResourceRequirements toDomain() {
            return new ResourceRequirements(requiredResources);
        }

        private static Resources from(ResourceRequirements resources) {
            return resources == null ? null : new Resources(resources.requiredResources());
        }
    }

    public record Consent(Boolean automatedTriageAccepted, Boolean informationConfirmed) {
        private TriageConsent toDomain() {
            return new TriageConsent(automatedTriageAccepted, informationConfirmed);
        }

        private static Consent from(TriageConsent consent) {
            return consent == null ? null : new Consent(
                    consent.automatedTriageAccepted(), consent.informationConfirmed());
        }
    }

    public static class InvalidDraftException extends RuntimeException {
        private InvalidDraftException(String message) {
            super(message);
        }
    }
}
