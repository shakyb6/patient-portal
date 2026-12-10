package com.patientportal.domain.records.repository;

import com.patientportal.domain.records.model.LabReport;

import java.util.List;
import java.util.Optional;

public interface LabReportRepository {
    void add(LabReport report);

    boolean existsById(String reportId);

    Optional<LabReport> findByIdAndPatientId(String reportId, String patientId);

    List<LabReport> findByPatientId(String patientId);
}
