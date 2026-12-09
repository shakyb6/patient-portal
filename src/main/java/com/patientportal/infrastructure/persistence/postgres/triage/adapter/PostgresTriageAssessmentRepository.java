package com.patientportal.infrastructure.persistence.postgres.triage.adapter;

import com.patientportal.domain.triage.model.TriageAssessment;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import com.patientportal.infrastructure.persistence.postgres.triage.entity.TriageAssessmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.triage.mapper.TriageAssessmentMapper;
import com.patientportal.infrastructure.persistence.postgres.triage.repository.TriageAssessmentJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresTriageAssessmentRepository implements TriageAssessmentRepository {
    private final TriageAssessmentJpaRepository jpaRepository;
    private final TriageAssessmentMapper mapper;

    public PostgresTriageAssessmentRepository(TriageAssessmentJpaRepository jpaRepository, TriageAssessmentMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void save(TriageAssessment assessment) {
        Objects.requireNonNull(assessment, "Triage assessment is required");
        var existing = jpaRepository.findById(assessment.getAssessmentId());
        if (existing.isPresent()) {
            TriageAssessmentJpaEntity entity = existing.get();
            if (!entity.getAppointmentId().equals(assessment.getAppointmentId())) {
                throw new IllegalArgumentException("Triage assessment appointment cannot be changed");
            }
            mapper.updateEntity(assessment, entity);
            return;
        }

        var entity = new TriageAssessmentJpaEntity(assessment.getAssessmentId(), assessment.getAppointmentId());
        mapper.updateEntity(assessment, entity);
        jpaRepository.save(entity);
    }

    @Override
    public Optional<TriageAssessment> findById(String assessmentId) {
        return jpaRepository.findById(assessmentId).map(mapper::toDomain);
    }

    @Override
    public List<TriageAssessment> findByAppointmentId(String appointmentId) {
        return jpaRepository.findByAppointmentId(appointmentId).stream().map(mapper::toDomain).toList();
    }
}
