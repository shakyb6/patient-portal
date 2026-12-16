package com.patientportal.application.triage;

import com.patientportal.domain.appointment.model.VisitType;

import java.util.List;

public interface TriageEngine {
    Integer score(Input input) throws TriageEngineUnavailableException;

    record Input(
            VisitType visitType,
            String reasonForVisit,
            String symptoms,
            String symptomDuration,
            Integer age,
            Boolean pregnant,
            List<String> chronicConditions,
            Boolean takingMedication,
            List<String> currentMedications,
            List<String> allergies
    ) {
    }
}
