package com.patientportal.domain.records.repository;

import com.patientportal.domain.records.model.Bill;

import java.util.List;
import java.util.Optional;

public interface BillRepository {
    void add(Bill bill);

    boolean existsById(String billId);

    Optional<Bill> findByIdAndPatientId(String billId, String patientId);

    List<Bill> findByPatientId(String patientId);
}
