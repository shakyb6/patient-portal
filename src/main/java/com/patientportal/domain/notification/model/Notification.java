package com.patientportal.domain.notification.model;

import com.patientportal.domain.appointment.model.VisitType;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Objects;

public record Notification(
        String notificationId, String patientId, Type type, String sourceId, Instant createdAt,
        VisitType visitType, LocalDateTime bookedStart, String replacementAppointmentId
) {
    public enum Type {
        APPOINTMENT_REMINDER, APPOINTMENT_CONFIRMED, APPOINTMENT_CANCELLED, APPOINTMENT_RESCHEDULED,
        INSURANCE_VERIFIED, INSURANCE_REJECTED
    }

    public Notification {
        requireId(notificationId);
        requireId(patientId);
        requireId(sourceId);
        Objects.requireNonNull(type, "Notification type is required");
        Objects.requireNonNull(createdAt, "Notification creation time is required");

        boolean insuranceAlert = type == Type.INSURANCE_VERIFIED || type == Type.INSURANCE_REJECTED;
        if (insuranceAlert ? bookedStart != null || visitType != null : bookedStart == null) {
            throw new IllegalArgumentException("Only appointment notifications carry booking details");
        }
        if (type == Type.APPOINTMENT_RESCHEDULED) {
            requireId(replacementAppointmentId);
            if (sourceId.equals(replacementAppointmentId)) {
                throw new IllegalArgumentException("Replacement appointment must differ from the original");
            }
        } else if (replacementAppointmentId != null) {
            throw new IllegalArgumentException("Only a reschedule notification links a replacement");
        }
    }

    private static void requireId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Notification identifiers are required");
        }
    }
}
