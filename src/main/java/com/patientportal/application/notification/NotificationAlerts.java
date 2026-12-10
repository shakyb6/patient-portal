package com.patientportal.application.notification;

import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.notification.model.Notification;
import com.patientportal.domain.notification.model.Notification.Type;
import com.patientportal.domain.notification.repository.NotificationRepository;
import com.patientportal.domain.records.model.InsurancePolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class NotificationAlerts {
    private final NotificationRepository notifications;
    private final Clock clock;

    public NotificationAlerts(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    public void appointmentConfirmed(Appointment appointment) {
        addAppointmentAlert(Type.APPOINTMENT_CONFIRMED, appointment, appointment, null);
    }

    public void appointmentCancelled(Appointment appointment) {
        addAppointmentAlert(Type.APPOINTMENT_CANCELLED, appointment, appointment, null);
    }

    public void appointmentRescheduled(Appointment original, Appointment replacement) {
        addAppointmentAlert(Type.APPOINTMENT_RESCHEDULED, original, replacement, replacement.getAppointmentId());
    }

    public void appointmentReminder(Appointment appointment) {
        addAppointmentAlert(Type.APPOINTMENT_REMINDER, appointment, appointment, null);
    }

    public void insuranceDecided(InsurancePolicy policy) {
        Type type = switch (policy.status()) {
            case VERIFIED -> Type.INSURANCE_VERIFIED;
            case REJECTED -> Type.INSURANCE_REJECTED;
            case PENDING_REVIEW -> throw new IllegalArgumentException("An insurance decision is required");
        };
        notifications.addIfAbsent(new Notification(UUID.randomUUID().toString(), policy.patientId(), type,
                policy.insuranceId(), clock.instant(), null, null, null));
    }

    private void addAppointmentAlert(Type type, Appointment source, Appointment booking, String replacementId) {
        notifications.addIfAbsent(new Notification(UUID.randomUUID().toString(), source.getPatientId(), type,
                source.getAppointmentId(), clock.instant(),
                booking.getIntake() == null ? null : booking.getIntake().visitType(),
                booking.getProposal().timeSlot().startTime(), replacementId));
    }
}
