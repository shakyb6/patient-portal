package com.patientportal.domain.appointment.policy;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.appointment.model.VisitType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.Set;
import java.util.stream.Stream;

import static com.patientportal.domain.appointment.model.ResourceType.DOCTOR;
import static com.patientportal.domain.appointment.model.ResourceType.FACILITY;
import static com.patientportal.domain.appointment.model.ResourceType.NURSE;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VisitSchedulingPolicyTest {
    private final VisitSchedulingPolicy policy = new VisitSchedulingPolicy();

    @ParameterizedTest
    @MethodSource("expectedRules")
    void returnsTheApprovedResourcesAndDuration(VisitType type, Set<ResourceType> resources, int minutes) {
        VisitSchedulingPolicy.Rule rule = policy.forVisitType(type);

        assertThat(rule.resourceRequirements().requiredResources()).isEqualTo(resources);
        assertThat(rule.duration()).isEqualTo(Duration.ofMinutes(minutes));
        assertThatThrownBy(() -> rule.resourceRequirements().requiredResources().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsMissingVisitType() {
        assertThatThrownBy(() -> policy.forVisitType(null)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Stream<Arguments> expectedRules() {
        return Stream.of(
                Arguments.of(VisitType.CONSULTATION, Set.of(DOCTOR, ROOM, FACILITY), 30),
                Arguments.of(VisitType.FOLLOW_UP, Set.of(DOCTOR, ROOM, FACILITY), 15),
                Arguments.of(VisitType.LAB, Set.of(NURSE, ROOM, FACILITY), 15),
                Arguments.of(VisitType.IMMUNIZATION, Set.of(NURSE, ROOM, FACILITY), 15),
                Arguments.of(VisitType.PROCEDURE, Set.of(DOCTOR, NURSE, ROOM, FACILITY), 45));
    }
}
