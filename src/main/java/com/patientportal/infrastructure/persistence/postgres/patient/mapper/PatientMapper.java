package com.patientportal.infrastructure.persistence.postgres.patient.mapper;

import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.model.Address;
import com.patientportal.domain.patient.model.EmergencyContact;

import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.AddressEmbeddable;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.EmergencyContactEmbeddable;

import org.springframework.stereotype.Component;

@Component
public class PatientMapper {

    public PatientJpaEntity toEntity(Patient patient) {

        return new PatientJpaEntity(
                patient.getPatientId(),
                patient.getFullName(),
                patient.getEmail(),
                patient.getPhoneNumber(),
                toAddressEmbeddable(patient.getAddress()),
                toEmergencyContactEmbeddable(
                        patient.getEmergencyContact()
                )
        );
    }

    public Patient toDomain(PatientJpaEntity entity) {

        return new Patient(
                entity.getPatientId(),
                entity.getFullName(),
                entity.getEmail(),
                entity.getPhoneNumber(),
                toAddress(entity.getAddress()),
                toEmergencyContact(entity.getEmergencyContact())
        );
    }

    private AddressEmbeddable toAddressEmbeddable(
            Address address
    ) {
        if (address == null) {
            return null;
        }

        return new AddressEmbeddable(
                address.addressLine1(),
                address.addressLine2(),
                address.city(),
                address.state(),
                address.postalCode(),
                address.country()
        );
    }

    private Address toAddress(AddressEmbeddable address) {

        if (address == null) {
            return null;
        }

        return new Address(
                address.getAddressLine1(),
                address.getAddressLine2(),
                address.getCity(),
                address.getState(),
                address.getPostalCode(),
                address.getCountry()
        );
    }

    private EmergencyContactEmbeddable toEmergencyContactEmbeddable(
            EmergencyContact contact
    ) {
        if (contact == null) {
            return null;
        }

        return new EmergencyContactEmbeddable(
                contact.contactName(),
                contact.relationship(),
                contact.phoneNumber()
        );
    }

    private EmergencyContact toEmergencyContact(
            EmergencyContactEmbeddable contact
    ) {
        if (contact == null) {
            return null;
        }

        return new EmergencyContact(
                contact.getContactName(),
                contact.getRelationship(),
                contact.getPhoneNumber()
        );
    }
}