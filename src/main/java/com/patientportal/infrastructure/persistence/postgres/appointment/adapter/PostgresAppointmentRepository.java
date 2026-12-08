package com.patientportal.infrastructure.persistence.postgres.appointment.adapter;

import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentState;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.appointment.mapper.AppointmentMapper;
import com.patientportal.infrastructure.persistence.postgres.appointment.repository.AppointmentJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresAppointmentRepository implements AppointmentRepository {
    private final AppointmentJpaRepository jpaRepository;
    private final AppointmentMapper mapper;

    public PostgresAppointmentRepository(AppointmentJpaRepository jpaRepository, AppointmentMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void save(Appointment appointment) {
        if (appointment == null) {
            throw new IllegalArgumentException("Appointment is required");
        }

        AppointmentState state = appointment.snapshot();
        var existing = jpaRepository.findById(state.appointmentId());
        if (existing.isPresent()) {
            AppointmentJpaEntity entity = existing.get();
            if (!entity.getPatientId().equals(state.patientId())) {
                throw new IllegalArgumentException("Appointment patient cannot be changed");
            }
            mapper.updateEntity(state, entity);
            return;
        }

        AppointmentJpaEntity entity = new AppointmentJpaEntity(state.appointmentId(), state.patientId());
        mapper.updateEntity(state, entity);
        jpaRepository.save(entity);
    }

    @Override
    public Optional<Appointment> findById(String appointmentId) {
        return jpaRepository.findById(appointmentId).map(mapper::toDomain);
    }

    @Override
    public Optional<Appointment> findByRequestReference(String requestReference) {
        if (requestReference == null || requestReference.isBlank()) {
            return Optional.empty();
        }
        return jpaRepository.findByRequestReference(requestReference).map(mapper::toDomain);
    }

    @Override
    public Optional<Appointment> findByAppointmentNumber(String appointmentNumber) {
        if (appointmentNumber == null || appointmentNumber.isBlank()) {
            return Optional.empty();
        }
        return jpaRepository.findByAppointmentNumber(appointmentNumber).map(mapper::toDomain);
    }

    @Override
    public List<Appointment> findByPatientId(String patientId) {
        return jpaRepository.findByPatientId(patientId).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<Appointment> findAll() {
        return jpaRepository.findAll().stream().map(mapper::toDomain).toList();
    }
}
