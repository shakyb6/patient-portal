package com.patientportal.infrastructure.persistence.postgres.records.adapter;

import com.patientportal.domain.records.model.Bill;
import com.patientportal.domain.records.repository.BillRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.records.mapper.BillMapper;
import com.patientportal.infrastructure.persistence.postgres.records.repository.BillJpaRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresBillRepository implements BillRepository {
    private final BillJpaRepository records;
    private final BillMapper mapper;
    private final EntityManager entityManager;

    public PostgresBillRepository(BillJpaRepository records, BillMapper mapper, EntityManager entityManager) {
        this.records = records;
        this.mapper = mapper;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public void add(Bill record) {
        var patient = entityManager.getReference(PatientJpaEntity.class, record.patientId());
        entityManager.persist(mapper.toEntity(record, patient));
    }

    @Override
    public boolean existsById(String id) {
        return records.existsById(id);
    }

    @Override
    public Optional<Bill> findByIdAndPatientId(String id, String patientId) {
        return records.findByBillIdAndPatient_PatientId(id, patientId).map(mapper::toDomain);
    }

    @Override
    public List<Bill> findByPatientId(String patientId) {
        return records.findByPatient_PatientIdOrderByIssuedOnDescBillIdAsc(patientId)
                .stream().map(mapper::toDomain).toList();
    }
}
