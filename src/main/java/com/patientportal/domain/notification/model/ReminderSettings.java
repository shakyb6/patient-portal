package com.patientportal.domain.notification.model;

public record ReminderSettings(int daysBefore) {
    public static final int MIN_DAYS = 1;
    public static final int MAX_DAYS = 90;

    public ReminderSettings {
        if (daysBefore < MIN_DAYS || daysBefore > MAX_DAYS) {
            throw new IllegalArgumentException("Reminder days must be between " + MIN_DAYS + " and " + MAX_DAYS);
        }
    }
}
