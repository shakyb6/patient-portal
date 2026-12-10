package com.patientportal.presentation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.patientportal.domain.notification.model.Notification;
import com.patientportal.domain.notification.model.Notification.Type;
import com.patientportal.domain.notification.repository.NotificationRepository.FeedPage;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationResponse(String notificationId, Type type, String sourceId, Instant createdAt,
                                   String title, LocalDateTime bookedStart, String replacementAppointmentId) {
    public static NotificationResponse from(Notification notification) {
        String title = switch (notification.type()) {
            case APPOINTMENT_REMINDER -> switch (notification.visitType()) {
                case LAB -> "Lab test reminder";
                case IMMUNIZATION -> "Immunization reminder";
                case null, default -> "Appointment reminder";
            };
            case APPOINTMENT_CONFIRMED -> "Appointment confirmed";
            case APPOINTMENT_CANCELLED -> "Appointment cancelled";
            case APPOINTMENT_RESCHEDULED -> "Appointment rescheduled";
            case INSURANCE_VERIFIED -> "Insurance verified";
            case INSURANCE_REJECTED -> "Insurance rejected";
        };
        return new NotificationResponse(notification.notificationId(), notification.type(), notification.sourceId(),
                notification.createdAt(), title, notification.bookedStart(), notification.replacementAppointmentId());
    }

    public record Page(List<NotificationResponse> items, int page, int size, long totalItems) {
        public static Page from(FeedPage result, int page, int size) {
            return new Page(result.items().stream().map(NotificationResponse::from).toList(), page, size, result.totalItems());
        }
    }
}
