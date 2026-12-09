package com.patientportal.application.triage;

import com.patientportal.domain.appointment.model.VisitType;

public interface TriageEngine {
    Integer score(Input input) throws TriageEngineUnavailableException;

    record Input(VisitType visitType) {
    }
}
