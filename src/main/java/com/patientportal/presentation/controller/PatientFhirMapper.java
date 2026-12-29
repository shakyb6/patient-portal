package com.patientportal.presentation.controller;

import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.patient.model.Patient;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.ContactPoint.ContactPointSystem;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.Reference;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;

@Component
public final class PatientFhirMapper {
    private static final String PATIENT_ID = "urn:patient-portal:patient-id";
    private static final String BOOKING_NUMBER = "urn:patient-portal:booking-number";
    private static final Pattern FHIR_ID = Pattern.compile("[A-Za-z0-9.-]{1,64}");
    private final Clock clinicClock;

    PatientFhirMapper(Clock clinicClock) {
        this.clinicClock = clinicClock;
    }

    org.hl7.fhir.r4.model.Patient patient(Patient source) {
        var patient = new org.hl7.fhir.r4.model.Patient();
        String patientId = source.getPatientId();
        if (FHIR_ID.matcher(patientId).matches()) {
            patient.setId(patientId);
        }
        patient.addIdentifier().setSystem(PATIENT_ID).setValue(patientId);
        patient.addName().setText(source.getFullName());
        patient.addTelecom().setSystem(ContactPointSystem.EMAIL).setValue(source.getEmail());
        if (source.getPhoneNumber() != null && !source.getPhoneNumber().isBlank()) {
            patient.addTelecom().setSystem(ContactPointSystem.PHONE).setValue(source.getPhoneNumber());
        }

        var address = source.getAddress();
        if (address != null) {
            var mapped = patient.addAddress().setCity(address.city()).setState(address.state())
                    .setPostalCode(address.postalCode()).setCountry(address.country());
            mapped.addLine(address.addressLine1());
            if (address.addressLine2() != null && !address.addressLine2().isBlank()) {
                mapped.addLine(address.addressLine2());
            }
        }
        return patient;
    }

    org.hl7.fhir.r4.model.Appointment appointment(Appointment source) {
        var appointment = new org.hl7.fhir.r4.model.Appointment();
        var slot = source.getProposal().timeSlot();
        ZoneId clinicZone = clinicClock.getZone();
        appointment.setId(source.getAppointmentId());
        appointment.addIdentifier().setSystem(BOOKING_NUMBER).setValue(source.getAppointmentNumber());
        appointment.setStatus(org.hl7.fhir.r4.model.Appointment.AppointmentStatus.BOOKED);
        appointment.setStart(Date.from(slot.startTime().atZone(clinicZone).toInstant()));
        appointment.setEnd(Date.from(slot.endTime().atZone(clinicZone).toInstant()));
        appointment.addServiceType().setText(source.getIntake().visitType().name());
        var patient = new Reference().setType("Patient")
                .setIdentifier(new Identifier().setSystem(PATIENT_ID).setValue(source.getPatientId()));
        appointment.addParticipant().setActor(patient)
                .setStatus(org.hl7.fhir.r4.model.Appointment.ParticipationStatus.ACCEPTED);
        return appointment;
    }

    Bundle appointments(List<Appointment> sources) {
        var bundle = new Bundle().setType(Bundle.BundleType.COLLECTION);
        for (Appointment source : sources) {
            bundle.addEntry().setFullUrl("urn:uuid:" + source.getAppointmentId()).setResource(appointment(source));
        }
        return bundle;
    }
}
