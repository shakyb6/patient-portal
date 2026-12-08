package com.patientportal.infrastructure.persistence.postgres.appointment.repository;

import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppointmentJpaRepository extends JpaRepository<AppointmentJpaEntity, String> {
    Optional<AppointmentJpaEntity> findByRequestReference(String requestReference);

    Optional<AppointmentJpaEntity> findByAppointmentNumber(String appointmentNumber);

    List<AppointmentJpaEntity> findByPatientId(String patientId);
}
