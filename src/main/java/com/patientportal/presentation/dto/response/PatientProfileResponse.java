
package com.patientportal.presentation.dto.response;

public record PatientProfileResponse(
        String patientId,
        String fullName,
        String email,
        String phoneNumber,
        AddressResponse address,
        EmergencyContactResponse emergencyContact
) {
}
