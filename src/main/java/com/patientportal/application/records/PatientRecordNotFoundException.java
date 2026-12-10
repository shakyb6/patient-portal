package com.patientportal.application.records;

public class PatientRecordNotFoundException extends RuntimeException {
    public PatientRecordNotFoundException() {
        super("Patient record not found");
    }
}
