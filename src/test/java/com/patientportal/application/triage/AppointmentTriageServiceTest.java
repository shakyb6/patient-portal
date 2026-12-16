package com.patientportal.application.triage;

import com.patientportal.application.appointment.AutomaticAppointmentProposalService;
import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.domain.appointment.model.*;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.triage.model.*;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import com.patientportal.infrastructure.triage.MockTriageEngine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AppointmentTriageServiceTest {
    private static final String ID = "synthetic-appointment";
    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 1, 1, 10, 0);
    private static final Instant AUDIT_START = Instant.parse("2026-01-01T00:00:00Z");

    private final AppointmentRepository appointments = mock(AppointmentRepository.class);
    private final TriageAssessmentRepository assessments = mock(TriageAssessmentRepository.class);
    private final TriageEngine engine = mock(TriageEngine.class);
    private final AutomaticAppointmentProposalService proposals = mock(AutomaticAppointmentProposalService.class);
    private final AppointmentTriageService service =
            new AppointmentTriageService(appointments, assessments, engine, proposals);

    @ParameterizedTest
    @CsvSource({
            "CONSULTATION, 30, ROUTINE, AWAITING_PROPOSAL",
            "FOLLOW_UP, 31, SOON, AWAITING_PROPOSAL",
            "CONSULTATION, 60, SOON, AWAITING_PROPOSAL",
            "FOLLOW_UP, 61, URGENT, AWAITING_PROPOSAL",
            "CONSULTATION, 80, URGENT, AWAITING_PROPOSAL",
            "FOLLOW_UP, 81, EMERGENCY, REFERRED_TO_CLINICAL_STAFF"
    })
    void completesAndRoutesByBand(VisitType visit, int score, UrgencyBand band, AppointmentStatus status)
            throws TriageEngineUnavailableException {
        Appointment appointment = validated(visit, true);
        var input = new TriageEngine.Input(visit, "Synthetic visit", null, null,
                30, null, null, false, null, null);
        when(engine.score(input)).thenReturn(score);

        service.start(ID);

        assertThat(appointment.getStatus()).isEqualTo(status);
        assertThat(appointment.getProposal()).isNull();
        verify(appointments).save(appointment);
        TriageAssessment assessment = savedAssessment();
        assertThat(assessment.getAppointmentId()).isEqualTo(ID);
        assertThat(assessment.getStatus()).isEqualTo(TriageAssessmentStatus.COMPLETED);
        assertThat(assessment.getResult().orElseThrow()).isEqualTo(new TriageResult(new UrgencyScore(score)));
        assertThat(assessment.getResult().orElseThrow().urgencyBand()).isEqualTo(band);
        assertThat(assessment.getAuditHistory()).extracting(TriageAuditEntry::event)
                .containsExactly(TriageAuditEvent.STARTED, TriageAuditEvent.COMPLETED);
        verify(engine).score(input);
    }

    @Test
    void mockReturnsTheSameValidScoreForBothEligibleVisits() {
        MockTriageEngine mockEngine = new MockTriageEngine();
        for (VisitType type : List.of(VisitType.CONSULTATION, VisitType.FOLLOW_UP)) {
            assertThat(mockEngine.score(new TriageEngine.Input(type, "Synthetic visit", null, null,
                    30, null, null, false, null, null))).isEqualTo(50);
        }
    }

    @ParameterizedTest
    @CsvSource({"LAB, true", "IMMUNIZATION, true", "PROCEDURE, true",
            "CONSULTATION, ", "FOLLOW_UP, false"})
    void rejectsIneligibleStarts(VisitType visit, Boolean consent) {
        Appointment appointment = validated(visit, consent);
        if (appointment.hasDeclinedMlTriage()) {
            appointment.referToClinicalStaff(CREATED);
        }
        assertRejectedWithoutScoring(appointment);
    }

    @Test
    void rejectsInvalidStart() {
        Appointment invalid = Appointment.createDraft(ID, "synthetic-patient", CREATED);
        invalid.submit("REQ-" + ID, CREATED);
        invalid.markInvalid(new ValidationResult(List.of()), CREATED);
        assertRejectedWithoutScoring(invalid);
    }

    @Test
    void rejectsDraftStart() {
        assertRejectedWithoutScoring(Appointment.createDraft(ID, "synthetic-patient", CREATED));
    }

    @Test
    void rejectsMissingAppointment() {
        assertThatThrownBy(() -> service.start(ID)).isInstanceOf(AppointmentNotFoundException.class);
        verifyNoInteractions(engine, assessments);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {-1, 101})
    void marksMissingOrInvalidScoresPending(Integer score) throws TriageEngineUnavailableException {
        Appointment appointment = validated(VisitType.CONSULTATION, true);
        when(engine.score(any())).thenReturn(score);

        service.start(ID);

        assertPending(appointment, TriageReasonCode.ASSESSMENT_INVALID);
    }

    @Test
    void marksExpectedEngineFailurePending() throws TriageEngineUnavailableException {
        Appointment appointment = validated(VisitType.CONSULTATION, true);
        when(engine.score(any())).thenThrow(new TriageEngineUnavailableException("Synthetic outage"));

        service.start(ID);

        assertPending(appointment, TriageReasonCode.ASSESSMENT_UNAVAILABLE);
    }

    @Test
    void propagatesProgrammingErrorsWithoutSaving() throws TriageEngineUnavailableException {
        validated(VisitType.CONSULTATION, true);
        IllegalArgumentException failure = new IllegalArgumentException("Synthetic programming error");
        when(engine.score(any())).thenThrow(failure);

        assertThatThrownBy(() -> service.start(ID)).isSameAs(failure);
        verify(appointments, never()).save(any());
        verify(assessments, never()).save(any());
    }

    @Test
    void retriesTheSameAssessmentAndAppendsAuditEvents() throws TriageEngineUnavailableException {
        Appointment appointment = validated(VisitType.FOLLOW_UP, true);
        appointment.startTriage(CREATED);
        appointment.markTriagePending(CREATED);
        TriageAssessment pending = pendingAssessment("first");
        when(assessments.findByAppointmentId(ID)).thenReturn(List.of(pending));
        when(engine.score(any())).thenReturn(61);

        service.retry(ID);

        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        TriageAssessment completed = savedAssessment();
        assertThat(completed.getAssessmentId()).isEqualTo(pending.getAssessmentId());
        assertThat(completed.getAuditHistory()).startsWith(pending.getAuditHistory().toArray(TriageAuditEntry[]::new));
        assertThat(completed.getAuditHistory()).extracting(TriageAuditEntry::event)
                .containsExactly(TriageAuditEvent.STARTED, TriageAuditEvent.MARKED_PENDING_REVIEW,
                        TriageAuditEvent.RETRIED, TriageAuditEvent.COMPLETED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "multiple", "in-progress", "appointment-not-pending", "ineligible"})
    void rejectsInconsistentOrIneligibleRetries(String scenario) {
        Appointment appointment = validated(VisitType.CONSULTATION, true);
        appointment.startTriage(CREATED);
        appointment.markTriagePending(CREATED);
        TriageAssessment pending = pendingAssessment("first");
        when(assessments.findByAppointmentId(ID)).thenReturn(switch (scenario) {
            case "missing" -> List.of();
            case "multiple" -> List.of(pending, pendingAssessment("second"));
            case "in-progress" -> List.of(TriageAssessment.start("first", ID, AUDIT_START));
            case "appointment-not-pending", "ineligible" -> List.of(pending);
            default -> throw new AssertionError(scenario);
        });
        if ("appointment-not-pending".equals(scenario)) {
            appointment.retryTriage(CREATED);
        }
        if ("ineligible".equals(scenario)) {
            var state = appointment.snapshot();
            // Simulate a stored pending appointment with missing consent.
            appointment = Appointment.restore(new AppointmentState(
                    ID, state.patientId(), state.requestReference(), null, AppointmentStatus.TRIAGE_PENDING,
                    state.intake(), state.clinicalContext(), state.preferences(), null, null, null,
                    CREATED, CREATED, CREATED, null, List.of(), null, null, null, null, null, null, null, null));
            when(appointments.findById(ID)).thenReturn(Optional.of(appointment));
        }

        assertThatThrownBy(() -> service.retry(ID)).isInstanceOf(AppointmentStatusConflictException.class);
        verifyNoInteractions(engine);
        verify(appointments, never()).save(any());
        verify(assessments, never()).save(any());
    }

    @Test
    void repeatedStartLeavesExistingAssessmentUntouched() {
        Appointment appointment = validated(VisitType.CONSULTATION, true);
        appointment.startTriage(CREATED);
        appointment.markTriagePending(CREATED);
        when(assessments.findByAppointmentId(ID)).thenReturn(List.of(pendingAssessment("first")));

        service.start(ID);

        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.TRIAGE_PENDING);
        verifyNoInteractions(engine);
        verify(appointments, never()).save(any());
        verify(assessments, never()).save(any());
    }

    private Appointment validated(VisitType visit, Boolean consent) {
        Appointment appointment = Appointment.createDraft(ID, "synthetic-patient", CREATED);
        appointment.updateDraft(new AppointmentIntake(visit, "Synthetic visit", null, null),
                new ClinicalContext(30, null, null, false, null, null),
                new AppointmentPreferences(null, null, CREATED.toLocalDate().plusDays(1),
                        LocalTime.of(10, 0), LocalTime.of(10, 30)),
                null, new TriageConsent(consent, true), CREATED);
        appointment.submit("REQ-" + ID, CREATED);
        appointment.markValidated(new ValidationResult(List.of()), CREATED);
        when(appointments.findById(ID)).thenReturn(Optional.of(appointment));
        return appointment;
    }

    private void assertRejectedWithoutScoring(Appointment appointment) {
        when(appointments.findById(ID)).thenReturn(Optional.of(appointment));
        AppointmentState original = appointment.snapshot();

        assertThatThrownBy(() -> service.start(ID)).isInstanceOf(AppointmentStatusConflictException.class);
        assertThat(appointment.snapshot()).isEqualTo(original);
        verifyNoInteractions(engine);
        verify(appointments, never()).save(any());
        verify(assessments, never()).save(any());
    }

    private void assertPending(Appointment appointment, TriageReasonCode reason) {
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.TRIAGE_PENDING);
        verify(appointments).save(appointment);
        TriageAssessment assessment = savedAssessment();
        assertThat(assessment.getStatus()).isEqualTo(TriageAssessmentStatus.PENDING_REVIEW);
        assertThat(assessment.getResult()).isEmpty();
        assertThat(assessment.getAuditHistory().getLast().reasonCode()).isEqualTo(reason);
    }

    private TriageAssessment savedAssessment() {
        ArgumentCaptor<TriageAssessment> saved = ArgumentCaptor.forClass(TriageAssessment.class);
        verify(assessments).save(saved.capture());
        return saved.getValue();
    }

    private static TriageAssessment pendingAssessment(String assessmentId) {
        return TriageAssessment.start(assessmentId, ID, AUDIT_START)
                .markPendingReview(TriageReasonCode.ASSESSMENT_UNAVAILABLE, AUDIT_START);
    }
}
