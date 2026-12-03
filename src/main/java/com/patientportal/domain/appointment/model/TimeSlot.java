package com.patientportal.domain.appointment.model;

import java.time.Duration;
import java.time.LocalDateTime;

public record TimeSlot(
        LocalDateTime startTime,
        LocalDateTime endTime
) {

    public TimeSlot {

        if (startTime == null || endTime == null) {
            throw new IllegalArgumentException(
                    "Start time and end time are required"
            );
        }

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }
    }

    public Duration duration() {
        return Duration.between(startTime, endTime);
    }

    public boolean overlaps(TimeSlot other) {
        return startTime.isBefore(other.endTime())
                && endTime.isAfter(other.startTime());
    }

    public boolean isFuture(LocalDateTime currentTime) {
        return startTime.isAfter(currentTime);
    }
}