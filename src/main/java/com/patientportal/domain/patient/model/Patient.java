
package com.patientportal.domain.patient.model;

public class Patient {

    private final String patientId;
    private final String fullName;
    private final String email;
    private final String phoneNumber;
    private final Address address;
    private final EmergencyContact emergencyContact;

    public Patient(String patientId, String fullName,
                   String email, String phoneNumber, Address address, EmergencyContact emergencyContact) {

        if (patientId == null || patientId.isBlank()) {
            throw new IllegalArgumentException("Patient ID is required");
        }

        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Patient name is required");
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Patient email is required");
        }

        this.patientId = patientId;
        this.fullName = fullName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.emergencyContact = emergencyContact;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public Address getAddress() {
        return address;
    }

    public EmergencyContact getEmergencyContact() {
        return emergencyContact;
    }


    public Patient withUpdatedContactDetails(
            String phoneNumber,
            Address address,
            EmergencyContact emergencyContact
    ) {
        return new Patient(
                this.patientId,
                this.fullName,
                this.email,
                phoneNumber,
                address,
                emergencyContact
        );
    }

}
