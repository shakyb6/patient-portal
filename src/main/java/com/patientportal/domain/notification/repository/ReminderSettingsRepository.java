package com.patientportal.domain.notification.repository;

import com.patientportal.domain.notification.model.ReminderSettings;

import java.util.Optional;

public interface ReminderSettingsRepository {
    Optional<ReminderSettings> find();

    void save(ReminderSettings settings);
}
