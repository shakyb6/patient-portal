package com.patientportal.presentation.dto.response;

import com.patientportal.domain.records.model.InsurancePolicy;
import com.patientportal.domain.records.model.InsurancePolicy.Status;
import com.patientportal.domain.records.repository.InsurancePolicyRepository.PendingPage;

import java.time.Instant;
import java.util.List;

public record InsuranceResponse(
        String insuranceId, String insurerName, Status status, Instant submittedAt, Instant reviewedAt,
        String rejectionReason
) {
    public static InsuranceResponse from(InsurancePolicy policy) {
        return new InsuranceResponse(policy.insuranceId(), policy.insurerName(), policy.status(),
                policy.submittedAt(), policy.reviewedAt(), policy.rejectionReason());
    }

    public record Detail(String insuranceId, String patientId, String insurerName, String memberNumber, String groupNumber,
                         Status status, Instant submittedAt, Instant reviewedAt, String rejectionReason) {
        public static Detail from(InsurancePolicy policy) {
            return new Detail(policy.insuranceId(), policy.patientId(), policy.insurerName(), policy.memberNumber(),
                    policy.groupNumber(), policy.status(), policy.submittedAt(), policy.reviewedAt(), policy.rejectionReason());
        }
    }

    public record Queue(List<InsuranceResponse> items, int page, int size, long totalItems) {
        public static Queue from(PendingPage results, int page, int size) {
            return new Queue(results.items().stream().map(InsuranceResponse::from).toList(), page, size, results.totalItems());
        }
    }
}
