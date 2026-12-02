
package com.patientportal.presentation.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PatientProfileUpdateRequest(

        @NotBlank
        @Pattern(regexp = "^[0-9]{10}$",
                message = "Phone number must contain 10 digits")
        String phoneNumber,

        @Valid
        AddressRequest address,

        @Valid
        EmergencyContactRequest emergencyContact

) {
}
