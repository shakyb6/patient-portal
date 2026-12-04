package com.patientportal.infrastructure.persistence.postgres.patient.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "patients")
public class PatientJpaEntity {

    @Id
    @Column(name = "patient_id")
    private String patientId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Embedded
    private AddressEmbeddable address;

    @Embedded
    private EmergencyContactEmbeddable emergencyContact;

    protected PatientJpaEntity() {
    }

    public PatientJpaEntity(
            String patientId,
            String fullName,
            String email,
            String phoneNumber,
            AddressEmbeddable address,
            EmergencyContactEmbeddable emergencyContact
    ) {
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

    public AddressEmbeddable getAddress() {
        return address;
    }

    public EmergencyContactEmbeddable getEmergencyContact() {
        return emergencyContact;
    }
}