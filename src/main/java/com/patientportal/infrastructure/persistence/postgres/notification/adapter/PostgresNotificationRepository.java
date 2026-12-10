package com.patientportal.infrastructure.persistence.postgres.notification.adapter;

import com.patientportal.domain.notification.model.Notification;
import com.patientportal.domain.notification.repository.NotificationRepository;
import com.patientportal.infrastructure.persistence.postgres.notification.mapper.NotificationMapper;
import com.patientportal.infrastructure.persistence.postgres.notification.repository.NotificationJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class PostgresNotificationRepository implements NotificationRepository {
    private final NotificationJpaRepository notifications;
    private final NotificationMapper mapper;

    public PostgresNotificationRepository(NotificationJpaRepository notifications, NotificationMapper mapper) {
        this.notifications = notifications;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void addIfAbsent(Notification notification) {
        notifications.insertIfAbsent(notification.notificationId(), notification.patientId(), notification.type().name(),
                notification.sourceId(), notification.createdAt(),
                notification.visitType() == null ? null : notification.visitType().name(), notification.bookedStart(),
                notification.replacementAppointmentId());
    }

    @Override
    public FeedPage findByPatientId(String patientId, int page, int size) {
        var results = notifications.findByPatient_PatientIdOrderByCreatedAtDescNotificationIdAsc(
                patientId, PageRequest.of(page, size));
        return new FeedPage(results.getContent().stream().map(mapper::toDomain).toList(), results.getTotalElements());
    }
}
