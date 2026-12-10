package com.patientportal.presentation.dto.request;

import com.patientportal.domain.records.model.InsurancePolicy.Status;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import static com.patientportal.domain.records.model.InsurancePolicy.REJECTION_REASON_LIMIT;

public record InsuranceDecisionRequest(
        @NotNull Status status, @Size(max = REJECTION_REASON_LIMIT) String rejectionReason
) {
    @AssertTrue(message = "Use VERIFIED or REJECTED and provide a reason only for rejection")
    public boolean isDecisionValid() {
        return switch (status) {
            case VERIFIED -> rejectionReason == null;
            case REJECTED -> rejectionReason != null && !rejectionReason.isBlank();
            case PENDING_REVIEW -> false;
            case null -> true;
        };
    }
}
