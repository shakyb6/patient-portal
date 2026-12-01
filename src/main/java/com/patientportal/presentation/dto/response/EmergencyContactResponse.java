
package com.patientportal.presentation.dto.response;

public record EmergencyContactResponse(
        String contactName,
        String relationship,
        String phoneNumber
) {
}
