package com.patientportal.infrastructure.persistence.postgres.notification.entity;

import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.notification.model.Notification.Type;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications",
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_type_source",
                columnNames = {"notification_type", "source_id"}),
        indexes = @Index(name = "idx_notifications_patient_feed", columnList = "patient_id, created_at, notification_id"))
public class NotificationJpaEntity {
    @Id
    @Column(name = "notification_id")
    private String notificationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private PatientJpaEntity patient;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false)
    private Type type;

    @Column(name = "source_id", nullable = false)
    private String sourceId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "visit_type")
    private VisitType visitType;

    @Column(name = "booked_start")
    private LocalDateTime bookedStart;

    @Column(name = "replacement_appointment_id")
    private String replacementAppointmentId;

    protected NotificationJpaEntity() {
    }

    public String getNotificationId() {
        return notificationId;
    }

    public String getPatientId() {
        return patient.getPatientId();
    }

    public Type getType() {
        return type;
    }

    public String getSourceId() {
        return sourceId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public VisitType getVisitType() {
        return visitType;
    }

    public LocalDateTime getBookedStart() {
        return bookedStart;
    }

    public String getReplacementAppointmentId() {
        return replacementAppointmentId;
    }
}
