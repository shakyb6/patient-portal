package com.patientportal.application.notification;

import com.patientportal.application.appointment.BookingLocks;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.repository.AppointmentRepository.ReminderCandidate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AppointmentReminderService {
    private final AppointmentRepository appointments;
    private final BookingLocks locks;
    private final NotificationAlerts alerts;
    private final Clock clock;

    public AppointmentReminderService(AppointmentRepository appointments, BookingLocks locks, NotificationAlerts alerts,
                                       Clock clock) {
        this.appointments = appointments;
        this.locks = locks;
        this.alerts = alerts;
        this.clock = clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void createIfDue(ReminderCandidate candidate, LocalDate reminderDate, LocalDate bookedDate) {
        locks.acquire(candidate.patientId(), List.of());
        LocalDateTime now = LocalDateTime.now(clock);
        if (!reminderDate.equals(now.toLocalDate())) {
            return;
        }
        appointments.findById(candidate.appointmentId())
                .filter(appointment -> appointment.getPatientId().equals(candidate.patientId()))
                .filter(appointment -> isDue(appointment, bookedDate, now))
                .ifPresent(alerts::appointmentReminder);
    }

    private static boolean isDue(Appointment appointment, LocalDate bookedDate, LocalDateTime now) {
        if (appointment.getStatus() != AppointmentStatus.CONFIRMED || appointment.getProposal() == null
                || appointment.getConfirmedAt() == null || appointment.getConfirmedAt().isAfter(now)) {
            return false;
        }
        var slot = appointment.getProposal().timeSlot();
        return slot.isFuture(now) && slot.startTime().toLocalDate().equals(bookedDate);
    }
}
