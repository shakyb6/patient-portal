package com.patientportal.infrastructure.persistence.postgres.records.repository;

import com.patientportal.infrastructure.persistence.postgres.records.entity.LabReportJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LabReportJpaRepository extends JpaRepository<LabReportJpaEntity, String> {
    Optional<LabReportJpaEntity> findByReportIdAndPatient_PatientId(String id, String patientId);

    List<LabReportJpaEntity> findByPatient_PatientIdOrderByReportedOnDescReportIdAsc(String patientId);
}
