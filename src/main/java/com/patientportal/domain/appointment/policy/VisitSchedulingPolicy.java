package com.patientportal.domain.appointment.policy;

import com.patientportal.domain.appointment.model.ResourceRequirements;
import com.patientportal.domain.appointment.model.VisitType;

import java.time.Duration;
import java.util.Set;

import static com.patientportal.domain.appointment.model.ResourceType.DOCTOR;
import static com.patientportal.domain.appointment.model.ResourceType.FACILITY;
import static com.patientportal.domain.appointment.model.ResourceType.NURSE;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;

public final class VisitSchedulingPolicy {
    public Rule forVisitType(VisitType visitType) {
        if (visitType == null) {
            throw new IllegalArgumentException("Visit type is required");
        }

        return switch (visitType) {
            case CONSULTATION -> new Rule(new ResourceRequirements(Set.of(DOCTOR, ROOM, FACILITY)),
                    Duration.ofMinutes(30));
            case FOLLOW_UP -> new Rule(new ResourceRequirements(Set.of(DOCTOR, ROOM, FACILITY)),
                    Duration.ofMinutes(15));
            case LAB, IMMUNIZATION -> new Rule(new ResourceRequirements(Set.of(NURSE, ROOM, FACILITY)),
                    Duration.ofMinutes(15));
            case PROCEDURE -> new Rule(new ResourceRequirements(Set.of(DOCTOR, NURSE, ROOM, FACILITY)),
                    Duration.ofMinutes(45));
        };
    }

    public record Rule(ResourceRequirements resourceRequirements, Duration duration) {
    }
}
