package com.patientportal.domain.resource.model;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record WorkingPeriod(DayOfWeek day, LocalTime startTime, LocalTime endTime) {
    public WorkingPeriod {
        if (day == null || startTime == null || endTime == null) {
            throw new IllegalArgumentException("Working day, start time, and end time are required");
        }
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Working period must end after it starts on the same day");
        }
    }
}
