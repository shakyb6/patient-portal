package com.patientportal.infrastructure.scheduling;

import com.patientportal.application.notification.AppointmentReminderService;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.notification.repository.ReminderSettingsRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

@Component
public class AppointmentReminderJob {
    private final AppointmentRepository appointments;
    private final ReminderSettingsRepository settings;
    private final AppointmentReminderService reminders;
    private final Clock clock;

    public AppointmentReminderJob(AppointmentRepository appointments, ReminderSettingsRepository settings,
                                 AppointmentReminderService reminders, Clock clock) {
        this.appointments = appointments;
        this.settings = settings;
        this.reminders = reminders;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.HOURS)
    public void generateDueReminders() {
        settings.find().ifPresent(setting -> {
            LocalDate reminderDate = LocalDate.now(clock);
            LocalDate bookedDate = reminderDate.plusDays(setting.daysBefore());
            appointments.findConfirmedReminderCandidates(bookedDate.atStartOfDay(), bookedDate.plusDays(1).atStartOfDay())
                    .forEach(candidate -> reminders.createIfDue(candidate, reminderDate, bookedDate));
        });
    }
}
