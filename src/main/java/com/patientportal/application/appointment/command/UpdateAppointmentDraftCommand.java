package com.patientportal.application.appointment.command;

import com.patientportal.domain.appointment.model.*;

public record UpdateAppointmentDraftCommand(
        AppointmentIntake intake,
        ClinicalContext clinicalContext,
        AppointmentPreferences preferences,
        ResourceRequirements resourceRequirements,
        TriageConsent triageConsent
) {
}