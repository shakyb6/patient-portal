
package com.patientportal.domain.patient.repository;

import com.patientportal.domain.patient.model.Patient;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface PatientRepository {

    Optional<Patient> findById(String patientId);

    List<Patient> findAllById(Set<String> patientIds);

    Optional<Patient> findByEmail(String email);

    List<Patient> findAll();

    void save(Patient patient);
}
