package com.patientportal.domain.appointment.repository;

import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.AppointmentSummary;
import com.patientportal.domain.appointment.model.VisitType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AppointmentRepository {

    void save(Appointment appointment);

    void deleteDraft(Appointment appointment);

    Optional<Appointment> findById(String appointmentId);

    // Reload the appointment after acquiring booking locks in the current transaction.
    default Optional<Appointment> reloadById(String appointmentId) {
        return findById(appointmentId);
    }

    Optional<Appointment> findByRequestReference(
            String requestReference
    );

    Optional<Appointment> findByAppointmentNumber(
            String appointmentNumber
    );

    List<Appointment> findByPatientId(String patientId);

    List<Appointment> findAll();

    AppointmentPage searchSubmitted(String identifier, AppointmentStatus status, VisitType visitType, int page, int size);

    Map<AppointmentStatus, Long> countSubmittedByStatus();

    List<ReminderCandidate> findConfirmedReminderCandidates(LocalDateTime from, LocalDateTime until);

    record ReminderCandidate(String appointmentId, String patientId) {
    }

    record AppointmentPage(List<AppointmentSummary> items, long totalItems) {
    }
}
