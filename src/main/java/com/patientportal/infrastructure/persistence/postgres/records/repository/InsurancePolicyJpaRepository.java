package com.patientportal.infrastructure.persistence.postgres.records.repository;

import com.patientportal.domain.records.model.InsurancePolicy;
import com.patientportal.infrastructure.persistence.postgres.records.entity.InsurancePolicyJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InsurancePolicyJpaRepository extends JpaRepository<InsurancePolicyJpaEntity, String> {
    Optional<InsurancePolicyJpaEntity> findByInsuranceIdAndPatient_PatientId(String id, String patientId);

    List<InsurancePolicyJpaEntity> findByPatient_PatientIdOrderBySubmittedAtDescInsuranceIdAsc(String patientId);

    Page<InsurancePolicyJpaEntity> findByStatusOrderBySubmittedAtDescInsuranceIdAsc(InsurancePolicy.Status status, Pageable pageable);
}
