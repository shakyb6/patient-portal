package com.patientportal.infrastructure.persistence.postgres.triage;

import com.patientportal.application.triage.AppointmentTriageService;
import com.patientportal.application.triage.TriageEngine;
import com.patientportal.application.triage.TriageEngineUnavailableException;
import com.patientportal.domain.appointment.model.*;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.triage.model.*;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(PostgresTriageAssessmentRepositoryTest.Config.class)
@EnabledIfEnvironmentVariable(named = "APPOINTMENT_TEST_JDBC_URL", matches = "jdbc:postgresql:.*")
class PostgresAppointmentTriageServiceTest {
    @Autowired
    private AppointmentTriageService service;
    @Autowired
    private AppointmentRepository appointments;
    @Autowired
    private TriageAssessmentRepository assessments;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @PersistenceContext
    private EntityManager entityManager;
    @MockitoSpyBean
    private TriageEngine engine;

    @ParameterizedTest
    @EnumSource(value = VisitType.class, names = {"CONSULTATION", "FOLLOW_UP"})
    void commitsMockResultAndIgnoresRepeatedStart(VisitType visit) throws TriageEngineUnavailableException {
        Appointment appointment = validated(visit);
        String id = appointment.getAppointmentId();

        service.start(id);
        TriageAssessment original = onlyAssessment(id);
        assertThat(original.getStatus()).isEqualTo(TriageAssessmentStatus.COMPLETED);
        assertThat(original.getResult()).contains(new TriageResult(new UrgencyScore(50)));
        assertThat(reload(id).getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);

        service.start(id);

        TriageAssessment repeated = onlyAssessment(id);
        assertThat(repeated.getAssessmentId()).isEqualTo(original.getAssessmentId());
        assertThat(repeated.getAuditHistory()).isEqualTo(original.getAuditHistory());
        assertThat(repeated.getResult()).isEqualTo(original.getResult());
        verify(engine).score(new TriageEngine.Input(visit));
    }

    @Test
    void commitsExpectedFailureThenRetriesSameAssessment() throws TriageEngineUnavailableException {
        String id = validated(VisitType.FOLLOW_UP).getAppointmentId();
        doThrow(new TriageEngineUnavailableException("Synthetic outage")).doReturn(81).when(engine).score(any());

        service.start(id);
        TriageAssessment pending = onlyAssessment(id);
        assertThat(reload(id).getStatus()).isEqualTo(AppointmentStatus.TRIAGE_PENDING);
        assertThat(pending.getStatus()).isEqualTo(TriageAssessmentStatus.PENDING_REVIEW);
        assertThat(pending.getResult()).isEmpty();
        assertThat(pending.getAuditHistory().getLast().reasonCode())
                .isEqualTo(TriageReasonCode.ASSESSMENT_UNAVAILABLE);

        service.retry(id);

        TriageAssessment completed = onlyAssessment(id);
        assertThat(reload(id).getStatus()).isEqualTo(AppointmentStatus.REFERRED_TO_CLINICAL_STAFF);
        assertThat(completed.getAssessmentId()).isEqualTo(pending.getAssessmentId());
        assertThat(completed.getResult()).contains(new TriageResult(new UrgencyScore(81)));
        assertThat(completed.getAuditHistory()).startsWith(pending.getAuditHistory().toArray(TriageAuditEntry[]::new));
        assertThat(completed.getAuditHistory()).extracting(TriageAuditEntry::event)
                .containsExactly(TriageAuditEvent.STARTED, TriageAuditEvent.MARKED_PENDING_REVIEW,
                        TriageAuditEvent.RETRIED, TriageAuditEvent.COMPLETED);
    }

    @Test
    void overlappingStartsCommitOnlyTheWinner() throws TriageEngineUnavailableException {
        String id = validated(VisitType.CONSULTATION).getAppointmentId();
        TransactionTemplate overlapping = new TransactionTemplate(transactionManager);
        overlapping.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        doAnswer(invocation -> {
            overlapping.executeWithoutResult(ignored -> service.start(id));
            return 81;
        }).doReturn(61).when(engine).score(any());

        assertThatThrownBy(() -> service.start(id)).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(reload(id).getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        TriageAssessment winner = onlyAssessment(id);
        assertThat(winner.getResult()).contains(new TriageResult(new UrgencyScore(61)));
        assertThat(winner.getAuditHistory()).extracting(TriageAuditEntry::event)
                .containsExactly(TriageAuditEvent.STARTED, TriageAuditEvent.COMPLETED);
        verify(engine, times(2)).score(any());
    }

    @Test
    void databaseWriteFailureRollsBackBothAggregates() {
        Appointment original = validated(VisitType.CONSULTATION);
        String id = original.getAppointmentId();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> transaction.executeWithoutResult(ignored -> {
            entityManager.createNativeQuery("""
                    alter table {h-schema}appointments add constraint test_reject_proposal
                    check (status <> 'AWAITING_PROPOSAL') not valid
                    """).executeUpdate();
            service.start(id);
        })).isInstanceOf(DataIntegrityViolationException.class).hasStackTraceContaining("test_reject_proposal");

        assertThat(reload(id).snapshot()).isEqualTo(original.snapshot());
        assertThat(assessments.findByAppointmentId(id)).isEmpty();
    }

    private Appointment validated(VisitType visitType) {
        LocalDateTime created = LocalDateTime.now().minusHours(1);
        String id = UUID.randomUUID().toString();
        Appointment appointment = Appointment.createDraft(id, "synthetic-patient", created);
        appointment.updateDraft(new AppointmentIntake(visitType, "Synthetic visit", null, null),
                new ClinicalContext(30, null, null, false, null, null),
                new AppointmentPreferences(null, null, created.toLocalDate().plusDays(1),
                        LocalTime.of(10, 0), LocalTime.of(10, 30)),
                null, new TriageConsent(true, true), created);
        appointment.submit("REQ-" + id, created);
        appointment.markValidated(new ValidationResult(List.of()), created);
        appointments.save(appointment);
        return appointment;
    }

    private Appointment reload(String appointmentId) {
        return appointments.findById(appointmentId).orElseThrow();
    }

    private TriageAssessment onlyAssessment(String appointmentId) {
        List<TriageAssessment> found = assessments.findByAppointmentId(appointmentId);
        assertThat(found).hasSize(1);
        return found.getFirst();
    }
}
