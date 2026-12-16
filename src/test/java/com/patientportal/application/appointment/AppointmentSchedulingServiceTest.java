package com.patientportal.application.appointment;

import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentIntake;
import com.patientportal.domain.appointment.model.AppointmentPreferences;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentState;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.model.TriageConsent;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.service.AppointmentValidationService;
import com.patientportal.domain.triage.model.TriageAssessment;
import com.patientportal.domain.triage.model.TriageReasonCode;
import com.patientportal.domain.triage.model.TriageResult;
import com.patientportal.domain.triage.model.UrgencyScore;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static com.patientportal.domain.appointment.model.AppointmentStatus.AWAITING_PROPOSAL;
import static com.patientportal.domain.appointment.model.AppointmentStatus.REFERRED_TO_CLINICAL_STAFF;
import static com.patientportal.domain.appointment.model.AppointmentStatus.VALIDATED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AppointmentSchedulingServiceTest {
    private static final String ID = "synthetic-appointment";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 9, 0);
    private static final LocalDate TODAY = NOW.toLocalDate();
    private static final LocalDate TOMORROW = TODAY.plusDays(1);
    private static final LocalDate THROUGH = TODAY.plusDays(7);
    private static final Instant ASSESSED_AT = Instant.parse("2026-12-07T08:00:00Z");
    private static final TriageConsent CONSENT = new TriageConsent(true, true);
    private static final AppointmentPreferences PREFERENCES =
            new AppointmentPreferences("preferred-doctor", "preferred-facility", TOMORROW, LocalTime.of(15, 0), null);

    private final AppointmentRepository appointments = mock(AppointmentRepository.class);
    private final TriageAssessmentRepository assessments = mock(TriageAssessmentRepository.class);
    private final SlotGenerationService slots = mock(SlotGenerationService.class);
    private final AppointmentSchedulingService service = new AppointmentSchedulingService(appointments, assessments, slots,
            mock(AppointmentValidationService.class));

    @ParameterizedTest
    @ValueSource(ints = {0, 30})
    void routineUsesStandardPreferenceRanking(int score) {
        triaged(score);
        AppointmentProposal candidate = proposal(TOMORROW);
        when(slots.generate(VisitType.CONSULTATION, PREFERENCES, NOW, TOMORROW, THROUGH, 1))
                .thenReturn(List.of(candidate));

        assertThat(find()).containsExactly(candidate);
        verify(appointments, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(ints = {31, 60})
    void soonUsesEarliestRanking(int score) {
        triaged(score);
        AppointmentProposal candidate = proposal(TOMORROW);
        when(slots.generateEarliest(VisitType.CONSULTATION, PREFERENCES, NOW, TOMORROW, THROUGH, 1))
                .thenReturn(List.of(candidate));

        assertThat(find()).containsExactly(candidate);
        verify(appointments, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(ints = {30, 31})
    void routineAndSoonStayAwaitingProposalWhenNoSlotsAreAvailable(int score) {
        Appointment appointment = triaged(score);

        assertThat(find()).isEmpty();
        assertThat(appointment.getStatus()).isEqualTo(AWAITING_PROPOSAL);
        verify(appointments, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(ints = {61, 80})
    void urgentUsesSameDayEvenWhenRequestedSearchStartsTomorrow(int score) {
        Appointment appointment = triaged(score);
        AppointmentProposal candidate = proposal(TODAY);
        when(slots.generate(VisitType.CONSULTATION, PREFERENCES, NOW, TODAY, TODAY, 1)).thenReturn(List.of(candidate));

        assertThat(find()).containsExactly(candidate);
        assertThat(appointment.getStatus()).isEqualTo(AWAITING_PROPOSAL);
        verify(appointments, never()).save(any());
    }

    @Test
    void urgentRefersOnceWhenSameDaySearchReturnsEmpty() {
        Appointment appointment = triaged(80);
        when(slots.generate(VisitType.CONSULTATION, PREFERENCES, NOW, TOMORROW, THROUGH, 1))
                .thenReturn(List.of(proposal(TOMORROW)));

        assertThat(find()).isEmpty();
        assertThat(find()).isEmpty();
        assertThat(appointment.getStatus()).isEqualTo(REFERRED_TO_CLINICAL_STAFF);
        verify(slots).generate(VisitType.CONSULTATION, PREFERENCES, NOW, TODAY, TODAY, 1);
        verify(slots, never()).generate(VisitType.CONSULTATION, PREFERENCES, NOW, TOMORROW, THROUGH, 1);
        verify(appointments).save(appointment);
        verify(assessments).findByAppointmentId(ID);
        verify(assessments, never()).save(any());
    }

    @Test
    void searchFailurePropagatesWithoutReferral() {
        Appointment appointment = triaged(61);
        IllegalStateException failure = new IllegalStateException("Synthetic search failure");
        when(slots.generate(VisitType.CONSULTATION, PREFERENCES, NOW, TODAY, TODAY, 1)).thenThrow(failure);

        assertThatThrownBy(this::find).isSameAs(failure);
        assertThat(appointment.getStatus()).isEqualTo(AWAITING_PROPOSAL);
        verify(appointments, never()).save(any());
    }

    @Test
    void persistenceFailurePropagates() {
        Appointment appointment = triaged(61);
        IllegalStateException failure = new IllegalStateException("Synthetic write failure");
        doThrow(failure).when(appointments).save(appointment);

        assertThatThrownBy(this::find).isSameAs(failure);
        verify(assessments, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(ints = {81, 100})
    void emergencyResultNeverGeneratesSlotsEvenIfAwaitingProposal(int score) {
        triaged(score);

        assertThat(find()).isEmpty();
        verifyNoInteractions(slots);
        verify(appointments, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"CONSULTATION,true", "FOLLOW_UP,false"})
    void existingClinicalReferralsSkipAssessmentAndScheduling(VisitType visit, Boolean consent) {
        stored(visit, REFERRED_TO_CLINICAL_STAFF, new TriageConsent(consent, true));

        assertThat(find()).isEmpty();
        verifyNoInteractions(assessments, slots);
        verify(appointments, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"DRAFT", "INVALID", "VALIDATED", "TRIAGE_PENDING"})
    void rejectsAppointmentsThatAreNotReady(AppointmentStatus status) {
        stored(VisitType.CONSULTATION, status, new TriageConsent(null, true));

        assertThatThrownBy(this::find).isInstanceOf(AppointmentStatusConflictException.class);
        verifyNoInteractions(assessments, slots);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = {false, true})
    void awaitingProposalStillRequiresCompleteTriageConsent(Boolean consent) {
        stored(VisitType.FOLLOW_UP, AWAITING_PROPOSAL, new TriageConsent(consent, !Boolean.TRUE.equals(consent)));

        assertThatThrownBy(this::find).isInstanceOf(AppointmentStatusConflictException.class);
        verifyNoInteractions(assessments, slots);
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "pending", "ambiguous"})
    void requiresExactlyOneCompletedAssessment(String scenario) {
        stored(VisitType.CONSULTATION, AWAITING_PROPOSAL, CONSENT);
        TriageAssessment completed = completed("completed", 61);
        TriageAssessment pending = TriageAssessment.start("pending", ID, ASSESSED_AT)
                .markPendingReview(TriageReasonCode.ASSESSMENT_UNAVAILABLE, ASSESSED_AT);
        when(assessments.findByAppointmentId(ID)).thenReturn(switch (scenario) {
            case "missing" -> List.of();
            case "pending" -> List.of(pending);
            case "ambiguous" -> List.of(completed, pending);
            default -> throw new IllegalArgumentException(scenario);
        });

        assertThatThrownBy(this::find).isInstanceOf(AppointmentStatusConflictException.class);
        verifyNoInteractions(slots);
        verify(appointments, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"LAB,VALIDATED,", "IMMUNIZATION,AWAITING_PROPOSAL,false", "PROCEDURE,VALIDATED,true"})
    void plannedServicesBypassTriage(VisitType type, AppointmentStatus status, Boolean consent) {
        stored(type, status, new TriageConsent(consent, true));
        AppointmentProposal candidate = proposal(TOMORROW);
        when(slots.generate(type, PREFERENCES, NOW, TOMORROW, THROUGH, 1)).thenReturn(List.of(candidate));

        assertThat(find()).containsExactly(candidate);
        verifyNoInteractions(assessments);
        verify(appointments, never()).save(any());
    }

    @Test
    void missingAppointmentsAndMalformedSearchesPropagate() {
        assertThatThrownBy(this::find).isInstanceOf(AppointmentNotFoundException.class);
        assertThatThrownBy(() -> service.findCandidates(ID, null, TOMORROW, THROUGH, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findCandidates(ID, NOW, THROUGH, TOMORROW, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findCandidates(ID, NOW, TOMORROW, THROUGH, 0))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(assessments, slots);
    }

    @Test
    void urgentReferralDomainGuardRejectsWrongStatusVisitAndTimestamp() {
        Appointment validated = stored(VisitType.CONSULTATION, VALIDATED, CONSENT);
        Appointment planned = stored(VisitType.LAB, AWAITING_PROPOSAL, CONSENT);
        Appointment triaged = stored(VisitType.FOLLOW_UP, AWAITING_PROPOSAL, CONSENT);

        assertThatThrownBy(() -> validated.referWhenUrgentSlotUnavailable(NOW))
                .isInstanceOf(AppointmentStatusConflictException.class);
        assertThatThrownBy(() -> planned.referWhenUrgentSlotUnavailable(NOW))
                .isInstanceOf(AppointmentStatusConflictException.class);
        assertThatThrownBy(() -> triaged.referWhenUrgentSlotUnavailable(NOW.minusHours(2)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private List<AppointmentProposal> find() {
        return service.findCandidates(ID, NOW, TOMORROW, THROUGH, 1);
    }

    private Appointment triaged(int score) {
        Appointment appointment = stored(VisitType.CONSULTATION, AWAITING_PROPOSAL, CONSENT);
        when(assessments.findByAppointmentId(ID)).thenReturn(List.of(completed("completed", score)));
        return appointment;
    }

    private Appointment stored(VisitType type, AppointmentStatus status, TriageConsent consent) {
        LocalDateTime created = NOW.minusHours(1);
        Appointment appointment = Appointment.restore(new AppointmentState(
                ID, "synthetic-patient", "request", null, status,
                new AppointmentIntake(type, "Synthetic visit", null, null), null, PREFERENCES, null, consent, null,
                created, created, created, null, List.of(), null, null, null, null, null, null, null, null));
        when(appointments.findById(ID)).thenReturn(Optional.of(appointment));
        return appointment;
    }

    private static TriageAssessment completed(String assessmentId, int score) {
        return TriageAssessment.start(assessmentId, ID, ASSESSED_AT)
                .complete(new TriageResult(new UrgencyScore(score)), ASSESSED_AT);
    }

    private static AppointmentProposal proposal(LocalDate date) {
        return new AppointmentProposal(new TimeSlot(date.atTime(10, 0), date.atTime(10, 30)),
                "doctor", null, "room", "facility");
    }
}
