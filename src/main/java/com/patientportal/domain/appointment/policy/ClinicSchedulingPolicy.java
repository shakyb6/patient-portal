package com.patientportal.domain.appointment.policy;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

public class ClinicSchedulingPolicy {

    private static final LocalTime OPENING_TIME =
            LocalTime.of(9, 0);

    private static final LocalTime CLOSING_TIME =
            LocalTime.of(17, 0);

    private static final int MAX_BOOKING_DAYS = 90;

    private static final Duration CANCELLATION_CUTOFF =
            Duration.ofHours(24);

    public boolean isWorkingDay(LocalDate date) {
        return date.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    public boolean isWithinWorkingHours(
            LocalTime startTime,
            LocalTime endTime
    ) {
        return endTime.isAfter(startTime)
                && !startTime.isBefore(OPENING_TIME)
                && !endTime.isAfter(CLOSING_TIME);
    }

    public int getMaxBookingDays() {
        return MAX_BOOKING_DAYS;
    }

    public LocalTime getOpeningTime() {
        return OPENING_TIME;
    }

    public LocalTime getClosingTime() {
        return CLOSING_TIME;
    }

    public Duration getCancellationCutoff() {
        return CANCELLATION_CUTOFF;
    }
}
