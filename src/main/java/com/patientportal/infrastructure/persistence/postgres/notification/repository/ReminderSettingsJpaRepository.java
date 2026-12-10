package com.patientportal.infrastructure.persistence.postgres.notification.repository;

import com.patientportal.infrastructure.persistence.postgres.notification.entity.ReminderSettingsJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ReminderSettingsJpaRepository extends JpaRepository<ReminderSettingsJpaEntity, Integer> {
    @Modifying
    @Query(value = """
            insert into {h-schema}reminder_settings (setting_id, days_before) values (1, :daysBefore)
            on conflict (setting_id) do update set days_before = excluded.days_before
            """, nativeQuery = true)
    void upsert(int daysBefore);
}
