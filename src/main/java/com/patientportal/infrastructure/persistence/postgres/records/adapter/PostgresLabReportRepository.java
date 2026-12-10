package com.patientportal.infrastructure.persistence.postgres.records.adapter;

import com.patientportal.domain.records.model.LabReport;
import com.patientportal.domain.records.repository.LabReportRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.records.mapper.LabReportMapper;
import com.patientportal.infrastructure.persistence.postgres.records.repository.LabReportJpaRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresLabReportRepository implements LabReportRepository {
    private final LabReportJpaRepository records;
    private final LabReportMapper mapper;
    private final EntityManager entityManager;

    public PostgresLabReportRepository(LabReportJpaRepository records, LabReportMapper mapper, EntityManager entityManager) {
        this.records = records;
        this.mapper = mapper;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public void add(LabReport record) {
        var patient = entityManager.getReference(PatientJpaEntity.class, record.patientId());
        entityManager.persist(mapper.toEntity(record, patient));
    }

    @Override
    public boolean existsById(String id) {
        return records.existsById(id);
    }

    @Override
    public Optional<LabReport> findByIdAndPatientId(String id, String patientId) {
        return records.findByReportIdAndPatient_PatientId(id, patientId).map(mapper::toDomain);
    }

    @Override
    public List<LabReport> findByPatientId(String patientId) {
        return records.findByPatient_PatientIdOrderByReportedOnDescReportIdAsc(patientId)
                .stream().map(mapper::toDomain).toList();
    }
}
