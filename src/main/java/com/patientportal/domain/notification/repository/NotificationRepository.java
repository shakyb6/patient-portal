package com.patientportal.domain.notification.repository;

import com.patientportal.domain.notification.model.Notification;

import java.util.List;

public interface NotificationRepository {
    void addIfAbsent(Notification notification);

    FeedPage findByPatientId(String patientId, int page, int size);

    record FeedPage(List<Notification> items, long totalItems) {
    }
}
