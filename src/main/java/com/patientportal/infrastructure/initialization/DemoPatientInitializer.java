package com.patientportal.infrastructure.initialization;

import com.patientportal.domain.patient.model.Address;
import com.patientportal.domain.patient.model.EmergencyContact;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;

import org.springframework.stereotype.Component;

@Component
public class DemoPatientInitializer {

    private final PatientRepository patientRepository;

    public DemoPatientInitializer(
            PatientRepository patientRepository
    ) {
        this.patientRepository = patientRepository;
    }

    public void initialize() {

        Patient patient1 = new Patient(
                "P101",
                "Asha Kumar",
                "asha@example.com",
                "9876543210",
                new Address(
                        "12 MG Road",
                        "Near City Hospital",
                        "Kochi",
                        "Kerala",
                        "682016",
                        "India"
                ),
                new EmergencyContact(
                        "Anil Kumar",
                        "Father",
                        "9876543212"
                )
        );

        Patient patient2 = new Patient(
                "P102",
                "Rahul Menon",
                "rahul@example.com",
                "9876543211",
                new Address(
                        "45 Park Avenue",
                        "Edappally",
                        "Kochi",
                        "Kerala",
                        "682024",
                        "India"
                ),
                new EmergencyContact(
                        "Meera Menon",
                        "Mother",
                        "9876543213"
                )
        );

        saveIfNotExists(patient1);
        saveIfNotExists(patient2);
    }

    private void saveIfNotExists(Patient patient) {

        if (patientRepository.findById(
                patient.getPatientId()).isEmpty()) {

            patientRepository.save(patient);
        }
    }
}