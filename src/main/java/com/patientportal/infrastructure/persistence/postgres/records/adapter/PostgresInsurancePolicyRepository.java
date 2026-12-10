package com.patientportal.infrastructure.persistence.postgres.records.adapter;

import com.patientportal.domain.records.model.InsurancePolicy;
import com.patientportal.domain.records.model.InsurancePolicy.InsuranceReviewConflictException;
import com.patientportal.domain.records.repository.InsurancePolicyRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.records.mapper.InsurancePolicyMapper;
import com.patientportal.infrastructure.persistence.postgres.records.repository.InsurancePolicyJpaRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresInsurancePolicyRepository implements InsurancePolicyRepository {
    private final InsurancePolicyJpaRepository records;
    private final InsurancePolicyMapper mapper;
    private final EntityManager entityManager;

    public PostgresInsurancePolicyRepository(InsurancePolicyJpaRepository records, InsurancePolicyMapper mapper, EntityManager entityManager) {
        this.records = records;
        this.mapper = mapper;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public void add(InsurancePolicy record) {
        var patient = entityManager.getReference(PatientJpaEntity.class, record.patientId());
        entityManager.persist(mapper.toEntity(record, patient));
    }

    @Override
    public Optional<InsurancePolicy> findById(String id) {
        return records.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<InsurancePolicy> findByIdAndPatientId(String id, String patientId) {
        return records.findByInsuranceIdAndPatient_PatientId(id, patientId).map(mapper::toDomain);
    }

    @Override
    public List<InsurancePolicy> findByPatientId(String patientId) {
        return records.findByPatient_PatientIdOrderBySubmittedAtDescInsuranceIdAsc(patientId)
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public PendingPage findPending(int page, int size) {
        var result = records.findByStatusOrderBySubmittedAtDescInsuranceIdAsc(
                InsurancePolicy.Status.PENDING_REVIEW, PageRequest.of(page, size));
        return new PendingPage(result.getContent().stream().map(mapper::toDomain).toList(), result.getTotalElements());
    }

    @Override
    @Transactional
    public void saveDecision(InsurancePolicy reviewed) {
        var entity = records.findById(reviewed.insuranceId()).orElseThrow(InsuranceReviewConflictException::new);
        if (entity.getStatus() != InsurancePolicy.Status.PENDING_REVIEW) {
            throw new InsuranceReviewConflictException();
        }
        var pending = mapper.toDomain(entity);
        var decision = pending.review(reviewed.status(), reviewed.reviewedByStaffId(), reviewed.reviewedAt(),
                reviewed.rejectionReason());
        entity.recordDecision(decision);
    }
}
