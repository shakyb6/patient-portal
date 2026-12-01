
package com.patientportal.domain.patient.model;

public record EmergencyContact(
        String contactName,
        String relationship,
        String phoneNumber
) {
    public EmergencyContact {
        if (contactName == null || contactName.isBlank()) {
            throw new IllegalArgumentException("Contact name is required");
        }
        if (relationship == null || relationship.isBlank()) {
            throw new IllegalArgumentException("Relationship is required");
        }
        if (phoneNumber == null || phoneNumber.isBlank()) {
            throw new IllegalArgumentException("Contact phone is required");
        }
    }
}
