package com.patientportal.infrastructure.persistence.postgres.notification.repository;

import com.patientportal.infrastructure.persistence.postgres.notification.entity.NotificationJpaEntity;
import jakarta.persistence.QueryHint;
import org.hibernate.jpa.HibernateHints;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

import java.time.Instant;
import java.time.LocalDateTime;

public interface NotificationJpaRepository extends JpaRepository<NotificationJpaEntity, String> {
    Page<NotificationJpaEntity> findByPatient_PatientIdOrderByCreatedAtDescNotificationIdAsc(String patientId, Pageable page);

    @Modifying
    @QueryHints(@QueryHint(name = HibernateHints.HINT_FLUSH_MODE, value = "COMMIT"))
    @Query(value = """
            insert into {h-schema}notifications
                (notification_id, patient_id, notification_type, source_id, created_at, visit_type,
                 booked_start, replacement_appointment_id)
            values (:id, :patientId, :type, :sourceId, :createdAt, :visitType, :bookedStart, :replacementId)
            on conflict (notification_type, source_id) do nothing
            """, nativeQuery = true)
    void insertIfAbsent(String id, String patientId, String type, String sourceId, Instant createdAt,
                        String visitType, LocalDateTime bookedStart, String replacementId);
}
