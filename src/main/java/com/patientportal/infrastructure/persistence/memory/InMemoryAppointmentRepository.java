package com.patientportal.infrastructure.persistence.memory;

import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryAppointmentRepository
        implements AppointmentRepository {

    private final Map<String, Appointment> appointments =
            new ConcurrentHashMap<>();

    @Override
    public void save(Appointment appointment) {

        if (appointment == null) {
            throw new IllegalArgumentException(
                    "Appointment is required"
            );
        }

        appointments.put(
                appointment.getAppointmentId(),
                appointment
        );
    }

    @Override
    public Optional<Appointment> findById(
            String appointmentId
    ) {

        return Optional.ofNullable(
                appointments.get(appointmentId)
        );
    }

    @Override
    public Optional<Appointment> findByRequestReference(
            String requestReference
    ) {

        if (requestReference == null
                || requestReference.isBlank()) {
            return Optional.empty();
        }

        return appointments.values()
                .stream()
                .filter(appointment ->
                        requestReference.equals(
                                appointment.getRequestReference()
                        )
                )
                .findFirst();
    }

    @Override
    public Optional<Appointment> findByAppointmentNumber(
            String appointmentNumber
    ) {

        if (appointmentNumber == null
                || appointmentNumber.isBlank()) {
            return Optional.empty();
        }

        return appointments.values()
                .stream()
                .filter(appointment ->
                        appointmentNumber.equals(
                                appointment.getAppointmentNumber()
                        )
                )
                .findFirst();
    }

    @Override
    public List<Appointment> findByPatientId(
            String patientId
    ) {

        return appointments.values()
                .stream()
                .filter(appointment ->
                        appointment.getPatientId()
                                .equals(patientId)
                )
                .toList();
    }

    @Override
    public List<Appointment> findAll() {

        return List.copyOf(appointments.values());
    }
}