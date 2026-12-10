package com.patientportal.infrastructure.persistence.postgres.notification.mapper;

import com.patientportal.domain.notification.model.Notification;
import com.patientportal.infrastructure.persistence.postgres.notification.entity.NotificationJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class NotificationMapper {
    public Notification toDomain(NotificationJpaEntity entity) {
        return new Notification(entity.getNotificationId(), entity.getPatientId(), entity.getType(),
                entity.getSourceId(), entity.getCreatedAt(), entity.getVisitType(), entity.getBookedStart(),
                entity.getReplacementAppointmentId());
    }
}
