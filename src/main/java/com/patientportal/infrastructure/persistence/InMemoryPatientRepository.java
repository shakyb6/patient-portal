
package com.patientportal.infrastructure.persistence;

import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;
import org.springframework.stereotype.Repository;

import java.util.*;

@Repository
public class InMemoryPatientRepository implements PatientRepository {

    private final Map<String, Patient> patients = new HashMap<>();

    public InMemoryPatientRepository() {

        // Existing patients from the clinic's records
        Patient patient1 = new Patient(
                "P101",
                "Asha Kumar",
                "asha@example.com",
                "9876543210"
        );

        Patient patient2 = new Patient(
                "P102",
                "Rahul Menon",
                "rahul@example.com",
                "9876543211"
        );

        patients.put(patient1.getPatientId(), patient1);
        patients.put(patient2.getPatientId(), patient2);
    }

    @Override
    public Optional<Patient> findById(String patientId) {
        return Optional.ofNullable(patients.get(patientId));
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
}
