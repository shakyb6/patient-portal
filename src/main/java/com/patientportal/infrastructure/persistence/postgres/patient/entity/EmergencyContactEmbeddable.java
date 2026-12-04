package com.patientportal.infrastructure.persistence.postgres.patient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class EmergencyContactEmbeddable {

    @Column(name = "emergency_contact_name")
    private String contactName;

    @Column(name = "emergency_contact_relationship")
    private String relationship;

    @Column(name = "emergency_contact_phone")
    private String phoneNumber;

    protected EmergencyContactEmbeddable() {
    }

    public EmergencyContactEmbeddable(
            String contactName,
            String relationship,
            String phoneNumber
    ) {
        this.contactName = contactName;
        this.relationship = relationship;
        this.phoneNumber = phoneNumber;
    }

    public String getContactName() {
        return contactName;
    }

    public String getRelationship() {
        return relationship;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }
}