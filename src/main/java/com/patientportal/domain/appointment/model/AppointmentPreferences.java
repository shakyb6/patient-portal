package com.patientportal.domain.appointment.model;

import java.time.LocalDate;
import java.time.LocalTime;

public record AppointmentPreferences(
        String preferredDoctorId,
        String preferredFacilityId,
        LocalDate preferredDate,
        LocalTime preferredStartTime,
        LocalTime preferredEndTime
) {

    public AppointmentPreferences {

        if (preferredStartTime != null
                && preferredEndTime != null
                && !preferredEndTime.isAfter(preferredStartTime)) {

            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }
    }
}