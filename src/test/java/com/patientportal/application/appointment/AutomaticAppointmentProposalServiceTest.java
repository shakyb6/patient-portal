package com.patientportal.application.appointment;

import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentIntake;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentState;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.ResourceRequirements;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.model.TriageConsent;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.policy.VisitSchedulingPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static com.patientportal.domain.appointment.model.AppointmentStatus.AWAITING_PATIENT_RESPONSE;
import static com.patientportal.domain.appointment.model.AppointmentStatus.VALIDATED;
import static com.patientportal.domain.appointment.model.ResourceType.DOCTOR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AutomaticAppointmentProposalServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 9, 0);

    private final AppointmentSchedulingService scheduling = mock(AppointmentSchedulingService.class);
    private final ClinicSchedulingPolicy clinic = new ClinicSchedulingPolicy();
    private final AutomaticAppointmentProposalService service =
            new AutomaticAppointmentProposalService(scheduling, new VisitSchedulingPolicy(), clinic);

    @ParameterizedTest
    @ValueSource(strings = {"absent", "empty", "conflicting"})
    void appliesSystemRequirementsAndPreservesRequestResources(String input) {
        ResourceRequirements requestResources = switch (input) {
            case "absent" -> null;
            case "empty" -> new ResourceRequirements(Set.of());
            case "conflicting" -> new ResourceRequirements(Set.of(DOCTOR));
            default -> throw new IllegalArgumentException(input);
        };
        Appointment appointment = stored(VisitType.LAB, VALIDATED, requestResources);
        AppointmentProposal candidate = candidate(NOW.plusHours(1), 15, "nurse");
        stubCandidates(appointment, candidate);

        service.submitIfReady(appointment, NOW);
        service.submitIfReady(appointment, NOW.plusMinutes(1));

        assertThat(appointment.getStatus()).isEqualTo(AWAITING_PATIENT_RESPONSE);
        assertThat(appointment.getProposal()).isEqualTo(candidate);
        assertThat(appointment.getResourceRequirements()).isEqualTo(requestResources);
        verify(scheduling).findCandidates(appointment, NOW, NOW.toLocalDate(),
                NOW.toLocalDate().plusDays(clinic.getMaxBookingDays()), 1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"past", "missing-nurse", "wrong-duration"})
    void rejectsMalformedCandidate(String defect) {
        Appointment appointment = stored(VisitType.LAB, VALIDATED, null);
        AppointmentProposal proposal = switch (defect) {
            case "past" -> candidate(NOW.minusHours(1), 15, "nurse");
            case "missing-nurse" -> candidate(NOW.plusHours(1), 15, null);
            case "wrong-duration" -> candidate(NOW.plusHours(1), 30, "nurse");
            default -> throw new IllegalArgumentException(defect);
        };
        stubCandidates(appointment, proposal);

        assertThatThrownBy(() -> service.submitIfReady(appointment, NOW)).isInstanceOf(RuntimeException.class);
        assertThat(appointment.getProposal()).isNull();
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {
            "DRAFT", "INVALID", "VALIDATED", "UNDER_TRIAGE", "TRIAGE_PENDING", "REFERRED_TO_CLINICAL_STAFF"
    })
    void skipsIneligibleSymptomBasedRequests(AppointmentStatus status) {
        Appointment appointment = stored(VisitType.CONSULTATION, status, null);

        service.submitIfReady(appointment, NOW);

        assertThat(appointment.getStatus()).isEqualTo(status);
        verifyNoInteractions(scheduling);
    }

    @Test
    void leavesPlannedRequestReadyForAnotherSearchWhenNoCandidateExists() {
        Appointment appointment = stored(VisitType.LAB, VALIDATED, null);

        service.submitIfReady(appointment, NOW);

        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        assertThat(appointment.getProposal()).isNull();
    }

    private void stubCandidates(Appointment appointment, AppointmentProposal candidate) {
        when(scheduling.findCandidates(appointment, NOW, NOW.toLocalDate(),
                NOW.toLocalDate().plusDays(clinic.getMaxBookingDays()), 1)).thenReturn(List.of(candidate));
    }

    private static AppointmentProposal candidate(LocalDateTime start, int minutes, String nurseId) {
        return new AppointmentProposal(new TimeSlot(start, start.plusMinutes(minutes)), null, nurseId, "room", "facility");
    }

    private static Appointment stored(VisitType visit, AppointmentStatus status, ResourceRequirements requirements) {
        return Appointment.restore(new AppointmentState(
                "appointment", "patient", "request", null, status, new AppointmentIntake(visit, "Synthetic", null, null),
                null, null, requirements, new TriageConsent(null, true), null, NOW, NOW, NOW,
                null, List.of(), null, null, null, null, null, null, null, null));
    }
}
