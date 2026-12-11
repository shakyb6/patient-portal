package com.patientportal.infrastructure.persistence.memory;

import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.AppointmentSummary;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.repository.AppointmentRepository;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class InMemoryAppointmentRepository
        implements AppointmentRepository {

    private final Map<String, Appointment> appointments =
            new ConcurrentHashMap<>();

    @Override
    public AppointmentPage searchSubmitted(String identifier, AppointmentStatus status, VisitType visitType,
                                           int page, int size) {
        List<AppointmentSummary> matches = appointments.values().stream()
                .filter(InMemoryAppointmentRepository::isSubmitted)
                .map(AppointmentSummary::from)
                .filter(item -> identifier == null || identifier.equals(item.appointmentId())
                        || identifier.equals(item.requestReference()) || identifier.equals(item.appointmentNumber()))
                .filter(item -> status == null || status == item.status())
                .filter(item -> visitType == null || visitType == item.visitType())
                .sorted(Comparator.comparing(AppointmentSummary::updatedAt).reversed()
                        .thenComparing(AppointmentSummary::appointmentId))
                .toList();
        return new AppointmentPage(matches.stream().skip((long) page * size).limit(size).toList(), matches.size());
    }

    @Override
    public Map<AppointmentStatus, Long> countSubmittedByStatus() {
        return appointments.values().stream()
                .filter(InMemoryAppointmentRepository::isSubmitted)
                .collect(Collectors.groupingBy(Appointment::getStatus, Collectors.counting()));
    }

    private static boolean isSubmitted(Appointment appointment) {
        return appointment.getSubmittedAt() != null && appointment.getStatus() != AppointmentStatus.DRAFT;
    }

    @Override
    public List<ReminderCandidate> findConfirmedReminderCandidates(LocalDateTime from, LocalDateTime until) {
        return appointments.values().stream()
                .filter(appointment -> appointment.getStatus() == AppointmentStatus.CONFIRMED)
                .filter(appointment -> appointment.getProposal() != null)
                .filter(appointment -> {
                    var start = appointment.getProposal().timeSlot().startTime();
                    return !start.isBefore(from) && start.isBefore(until);
                })
                .map(appointment -> new ReminderCandidate(appointment.getAppointmentId(), appointment.getPatientId()))
                .toList();
    }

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
    public void deleteDraft(Appointment appointment) {
        if (!appointments.remove(appointment.getAppointmentId(), appointment)) {
            throw new AppointmentStatusConflictException("Appointment was updated by another request");
        }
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
