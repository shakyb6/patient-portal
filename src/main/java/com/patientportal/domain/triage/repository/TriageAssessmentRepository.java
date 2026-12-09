package com.patientportal.domain.triage.repository;

import com.patientportal.domain.triage.model.TriageAssessment;

import java.util.List;
import java.util.Optional;

public interface TriageAssessmentRepository {
    void save(TriageAssessment assessment);

    Optional<TriageAssessment> findById(String assessmentId);

    List<TriageAssessment> findByAppointmentId(String appointmentId);
}
