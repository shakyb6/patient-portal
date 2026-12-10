package com.patientportal.presentation.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import static com.patientportal.domain.records.model.InsurancePolicy.IDENTIFIER_LIMIT;
import static com.patientportal.domain.records.model.InsurancePolicy.INSURER_NAME_LIMIT;

public record InsuranceSubmissionRequest(
        @NotBlank @Size(max = INSURER_NAME_LIMIT) String insurerName,
        @NotBlank @Size(max = IDENTIFIER_LIMIT) String memberNumber,
        @Size(max = IDENTIFIER_LIMIT) String groupNumber
) {
    @AssertTrue(message = "Group number must contain text when provided")
    public boolean isGroupNumberValid() {
        return groupNumber == null || !groupNumber.isBlank();
    }
}
