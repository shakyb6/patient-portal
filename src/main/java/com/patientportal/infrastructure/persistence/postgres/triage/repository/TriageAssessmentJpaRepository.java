package com.patientportal.infrastructure.persistence.postgres.triage.repository;

import com.patientportal.infrastructure.persistence.postgres.triage.entity.TriageAssessmentJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TriageAssessmentJpaRepository extends JpaRepository<TriageAssessmentJpaEntity, String> {
    List<TriageAssessmentJpaEntity> findByAppointmentId(String appointmentId);
}
