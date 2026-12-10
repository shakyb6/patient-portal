package com.patientportal.domain.notification;

import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.notification.model.Notification;
import com.patientportal.domain.notification.model.Notification.Type;
import com.patientportal.domain.notification.model.ReminderSettings;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationTest {
    private static final Instant CREATED = Instant.parse("2026-01-05T09:00:00Z");
    private static final LocalDateTime BOOKED = LocalDateTime.of(2026, 1, 7, 11, 0);

    @Test
    void validatesNotificationPayloads() {
        assertThat(new Notification("id", "patient", Type.APPOINTMENT_RESCHEDULED, "original",
                CREATED, VisitType.LAB, BOOKED, "replacement").replacementAppointmentId()).isEqualTo("replacement");
        assertThatThrownBy(() -> new Notification("id", "patient", Type.APPOINTMENT_RESCHEDULED, "original",
                CREATED, VisitType.LAB, BOOKED, "original")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Notification("id", "patient", Type.APPOINTMENT_REMINDER, "booking",
                CREATED, VisitType.LAB, null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Notification("id", "patient", Type.INSURANCE_VERIFIED, "insurance",
                CREATED, VisitType.LAB, BOOKED, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void settingsAcceptOnlyTheApprovedDayRange() {
        assertThat(new ReminderSettings(1).daysBefore()).isEqualTo(1);
        assertThat(new ReminderSettings(90).daysBefore()).isEqualTo(90);
        assertThatThrownBy(() -> new ReminderSettings(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReminderSettings(91)).isInstanceOf(IllegalArgumentException.class);
    }
}
