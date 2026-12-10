package com.patientportal.infrastructure.persistence.postgres.notification.adapter;

import com.patientportal.domain.notification.model.ReminderSettings;
import com.patientportal.domain.notification.repository.ReminderSettingsRepository;
import com.patientportal.infrastructure.persistence.postgres.notification.repository.ReminderSettingsJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresReminderSettingsRepository implements ReminderSettingsRepository {
    private final ReminderSettingsJpaRepository settings;

    public PostgresReminderSettingsRepository(ReminderSettingsJpaRepository settings) {
        this.settings = settings;
    }

    @Override
    public Optional<ReminderSettings> find() {
        return settings.findById(1).map(entity -> new ReminderSettings(entity.getDaysBefore()));
    }

    @Override
    @Transactional
    public void save(ReminderSettings value) {
        settings.upsert(value.daysBefore());
    }
}
