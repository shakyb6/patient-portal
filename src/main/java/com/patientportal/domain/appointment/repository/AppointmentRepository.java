package com.patientportal.domain.appointment.repository;

import com.patientportal.domain.appointment.model.Appointment;

import java.util.List;
import java.util.Optional;

public interface AppointmentRepository {

    void save(Appointment appointment);

    Optional<Appointment> findById(String appointmentId);

    Optional<Appointment> findByRequestReference(
            String requestReference
    );

    Optional<Appointment> findByAppointmentNumber(
            String appointmentNumber
    );

    List<Appointment> findByPatientId(String patientId);

    List<Appointment> findAll();
}