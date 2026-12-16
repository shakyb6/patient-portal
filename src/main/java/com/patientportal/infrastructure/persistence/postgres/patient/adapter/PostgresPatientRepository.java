package com.patientportal.infrastructure.persistence.postgres.patient.adapter;

import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.mapper.PatientMapper;
import com.patientportal.infrastructure.persistence.postgres.patient.repository.PatientJpaRepository;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public class PostgresPatientRepository implements PatientRepository {

    private final PatientJpaRepository jpaRepository;
    private final PatientMapper mapper;

    public PostgresPatientRepository(
            PatientJpaRepository jpaRepository,
            PatientMapper mapper
    ) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public void save(Patient patient) {
        jpaRepository.save(mapper.toEntity(patient));
    }

    @Override
    public Optional<Patient> findById(String patientId) {
        return jpaRepository.findById(patientId)
                .map(mapper::toDomain);
    }

    @Override
    public List<Patient> findAllById(Set<String> patientIds) {
        return jpaRepository.findAllById(patientIds).stream().map(mapper::toDomain).toList();
    }

    @Override
    public Optional<Patient> findByEmail(String email) {
        return jpaRepository.findByEmailIgnoreCase(email)
                .map(mapper::toDomain);
    }

    @Override
    public List<Patient> findAll() {
        return jpaRepository.findAll()
                .stream()
                .map(mapper::toDomain)
                .toList();
    }
}
