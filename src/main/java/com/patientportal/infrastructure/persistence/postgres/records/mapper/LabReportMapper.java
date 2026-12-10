package com.patientportal.infrastructure.persistence.postgres.records.mapper;

import com.patientportal.domain.records.model.LabReport;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.records.entity.LabReportJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class LabReportMapper {
    public LabReport toDomain(LabReportJpaEntity entity) {
        return new LabReport(entity.getReportId(), entity.getPatientId(),
                entity.getReference(), entity.getTitle(), entity.getReportedOn(),
                entity.getResultText());
    }

    public LabReportJpaEntity toEntity(LabReport record, PatientJpaEntity patient) {
        return new LabReportJpaEntity(record.reportId(), patient,
                record.reference(), record.title(), record.reportedOn(),
                record.resultText());
    }
}
