package com.patientportal.application.notification;

import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.repository.AppointmentRepository.ReminderCandidate;
import com.patientportal.domain.notification.model.ReminderSettings;
import com.patientportal.domain.notification.repository.ReminderSettingsRepository;
import com.patientportal.infrastructure.scheduling.AppointmentReminderJob;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AppointmentReminderJobTest {
    @Test
    void unsetSettingSkipsTheBookingQuery() {
        var appointments = mock(AppointmentRepository.class);
        var settings = mock(ReminderSettingsRepository.class);
        var reminders = mock(AppointmentReminderService.class);
        when(settings.find()).thenReturn(Optional.empty());

        new AppointmentReminderJob(appointments, settings, reminders, Clock.systemUTC()).generateDueReminders();

        verifyNoInteractions(appointments, reminders);
    }

    @Test
    void selectsTheBookedDayFromTheClinicLocalDate() {
        var appointments = mock(AppointmentRepository.class);
        var settings = mock(ReminderSettingsRepository.class);
        var reminders = mock(AppointmentReminderService.class);
        var clock = Clock.fixed(Instant.parse("2026-01-04T18:45:00Z"), ZoneId.of("Asia/Kolkata"));
        var bookedDay = LocalDate.of(2026, 1, 7);
        var candidate = new ReminderCandidate("appointment", "patient");
        when(settings.find()).thenReturn(Optional.of(new ReminderSettings(2)));
        when(appointments.findConfirmedReminderCandidates(bookedDay.atStartOfDay(), bookedDay.plusDays(1).atStartOfDay()))
                .thenReturn(List.of(candidate));

        new AppointmentReminderJob(appointments, settings, reminders, clock).generateDueReminders();

        verify(reminders).createIfDue(candidate, LocalDate.of(2026, 1, 5), bookedDay);
    }
}
