package com.patientportal.infrastructure.persistence.postgres.records.mapper;

import com.patientportal.domain.records.model.InsurancePolicy;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.records.entity.InsurancePolicyJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class InsurancePolicyMapper {
    public InsurancePolicy toDomain(InsurancePolicyJpaEntity entity) {
        return new InsurancePolicy(entity.getInsuranceId(), entity.getPatientId(),
                entity.getInsurerName(), entity.getMemberNumber(), entity.getGroupNumber(),
                entity.getStatus(), entity.getSubmittedAt(), entity.getReviewedByStaffId(), entity.getReviewedAt(), entity.getRejectionReason());
    }

    public InsurancePolicyJpaEntity toEntity(InsurancePolicy record, PatientJpaEntity patient) {
        return new InsurancePolicyJpaEntity(record.insuranceId(), patient,
                record.insurerName(), record.memberNumber(), record.groupNumber(),
                record.status(), record.submittedAt(), record.reviewedByStaffId(), record.reviewedAt(), record.rejectionReason());
    }
}
