package com.patientportal.infrastructure.persistence.postgres.records.mapper;

import com.patientportal.domain.records.model.Bill;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.records.entity.BillJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class BillMapper {
    public Bill toDomain(BillJpaEntity entity) {
        return new Bill(entity.getBillId(), entity.getPatientId(),
                entity.getReference(), entity.getIssuedOn(), entity.getDescription(),
                entity.getAmountDue(), entity.getCurrency());
    }

    public BillJpaEntity toEntity(Bill record, PatientJpaEntity patient) {
        return new BillJpaEntity(record.billId(), patient,
                record.reference(), record.issuedOn(), record.description(),
                record.amountDue(), record.currency());
    }
}
