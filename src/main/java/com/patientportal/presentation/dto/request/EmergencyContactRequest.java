
package com.patientportal.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record EmergencyContactRequest(
        @NotBlank String contactName,
        @NotBlank String relationship,
        @NotBlank
        @Pattern(regexp = "^[0-9]{10}$",
                message = "Emergency contact phone must contain 10 digits")
        String phoneNumber
) {
}
