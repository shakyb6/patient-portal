package com.patientportal.infrastructure.persistence.postgres.records.repository;

import com.patientportal.infrastructure.persistence.postgres.records.entity.BillJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BillJpaRepository extends JpaRepository<BillJpaEntity, String> {
    Optional<BillJpaEntity> findByBillIdAndPatient_PatientId(String id, String patientId);

    List<BillJpaEntity> findByPatient_PatientIdOrderByIssuedOnDescBillIdAsc(String patientId);
}
