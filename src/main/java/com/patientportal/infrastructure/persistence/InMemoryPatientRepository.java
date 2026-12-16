
package com.patientportal.infrastructure.persistence;

import com.patientportal.domain.patient.model.Address;
import com.patientportal.domain.patient.model.EmergencyContact;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;
import org.springframework.stereotype.Repository;

import java.util.*;

public class InMemoryPatientRepository implements PatientRepository {

    private final Map<String, Patient> patients = new HashMap<>();

    public InMemoryPatientRepository() {

        // Existing patients from the clinic's records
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

        patients.put(patient1.getPatientId(), patient1);
        patients.put(patient2.getPatientId(), patient2);
    }

    @Override
    public Optional<Patient> findById(String patientId) {
        return Optional.ofNullable(patients.get(patientId));
    }

    @Override
    public List<Patient> findAllById(Set<String> patientIds) {
        return patientIds.stream().map(patients::get).filter(Objects::nonNull).toList();
    }

    @Override
    public Optional<Patient> findByEmail(String email) {
        return patients.values()
                .stream()
                .filter(patient -> patient.getEmail().equalsIgnoreCase(email))
                .findFirst();
    }

    @Override
    public List<Patient> findAll() {
        return new ArrayList<>(patients.values());
    }

    @Override
    public void save(Patient patient) {
        if (patient == null) {
            throw new IllegalArgumentException("Patient cannot be null");
        }

        patients.put(patient.getPatientId(), patient);
    }
}
