package com.patientportal.infrastructure.persistence.postgres.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reminder_settings")
public class ReminderSettingsJpaEntity {
    @Id
    @Column(name = "setting_id")
    private Integer settingId;

    @Column(name = "days_before", nullable = false)
    private int daysBefore;

    protected ReminderSettingsJpaEntity() {
    }

    public int getDaysBefore() {
        return daysBefore;
    }
}
