package com.patientportal.domain.records.repository;

import com.patientportal.domain.records.model.InsurancePolicy;

import java.util.List;
import java.util.Optional;

public interface InsurancePolicyRepository {
    void add(InsurancePolicy policy);

    void saveDecision(InsurancePolicy reviewed);

    Optional<InsurancePolicy> findById(String insuranceId);

    Optional<InsurancePolicy> findByIdAndPatientId(String insuranceId, String patientId);

    List<InsurancePolicy> findByPatientId(String patientId);

    PendingPage findPending(int page, int size);

    record PendingPage(List<InsurancePolicy> items, long totalItems) {
    }
}
