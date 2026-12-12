package com.patientportal.domain.appointment.model;

import java.time.Instant;

public record AppointmentProposal(
        TimeSlot timeSlot,
        String doctorId,
        String nurseId,
        String roomId,
        String facilityId,
        String holdId,
        Instant holdExpiresAt
) {

    public AppointmentProposal {
        if ((holdId == null) != (holdExpiresAt == null)) {
            throw new IllegalArgumentException("Proposal hold ID and deadline must be recorded together");
        }

        if (timeSlot == null) {
            throw new IllegalArgumentException(
                    "Appointment time slot is required"
            );
        }

        if (facilityId == null || facilityId.isBlank()) {
            throw new IllegalArgumentException(
                    "Facility ID is required"
            );
        }
    }

    public AppointmentProposal(TimeSlot slot, String doctor, String nurse, String room, String facility) {
        this(slot, doctor, nurse, room, facility, null, null);
    }

    public boolean satisfies(ResourceRequirements requirements) {

        if (requirements == null
                || requirements.requiredResources() == null) {
            return false;
        }

        return (!requirements.requires(ResourceType.DOCTOR)
                || isPresent(doctorId))
                && (!requirements.requires(ResourceType.NURSE)
                || isPresent(nurseId))
                && (!requirements.requires(ResourceType.ROOM)
                || isPresent(roomId))
                && (!requirements.requires(ResourceType.FACILITY)
                || isPresent(facilityId));
    }

    private boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }
}
