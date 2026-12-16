package com.patientportal.infrastructure.persistence.postgres.appointment;

import com.patientportal.application.appointment.AppointmentSchedulingService;
import com.patientportal.application.appointment.AppointmentBookingService;
import com.patientportal.application.appointment.AutomaticAppointmentProposalService;
import com.patientportal.application.appointment.SlotGenerationService;
import com.patientportal.config.DomainServiceConfig;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.application.triage.AppointmentTriageService;
import com.patientportal.application.appointment.AppointmentRequestService;
import com.patientportal.application.appointment.DemoEmergencyCriteria;
import com.patientportal.application.appointment.command.UpdateAppointmentDraftCommand;
import com.patientportal.application.appointment.exception.AppointmentAccessDeniedException;
import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.notification.NotificationAlerts;
import com.patientportal.domain.appointment.model.*;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.AccountStatus;
import com.patientportal.domain.identity.model.UserAccount;
import com.patientportal.domain.identity.model.UserRole;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.infrastructure.persistence.postgres.appointment.adapter.PostgresAppointmentRepository;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.appointment.mapper.AppointmentMapper;
import com.patientportal.infrastructure.persistence.postgres.appointment.repository.AppointmentJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.notification.adapter.PostgresNotificationRepository;
import com.patientportal.infrastructure.persistence.postgres.notification.adapter.PostgresReminderSettingsRepository;
import com.patientportal.infrastructure.persistence.postgres.notification.entity.NotificationJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.notification.mapper.NotificationMapper;
import com.patientportal.infrastructure.persistence.postgres.notification.repository.NotificationJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.patient.repository.PatientJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.reservation.adapter.PostgresBookingLocks;
import com.patientportal.infrastructure.persistence.postgres.reservation.adapter.PostgresResourceReservationRepository;
import com.patientportal.infrastructure.persistence.postgres.reservation.entity.ResourceReservationJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.reservation.mapper.ResourceReservationMapper;
import com.patientportal.infrastructure.persistence.postgres.reservation.repository.ResourceReservationJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.adapter.PostgresFacilityRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.adapter.PostgresRoomRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.adapter.PostgresWorkingScheduleRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.entity.FacilityJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.FacilityMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.RoomMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.WorkingScheduleMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.repository.FacilityJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.triage.adapter.PostgresTriageAssessmentRepository;
import com.patientportal.infrastructure.persistence.postgres.triage.entity.TriageAssessmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.triage.mapper.TriageAssessmentMapper;
import com.patientportal.infrastructure.persistence.postgres.triage.repository.TriageAssessmentJpaRepository;
import com.patientportal.infrastructure.triage.MockTriageEngine;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(PostgresAppointmentRepositoryTest.Config.class)
@EnabledIfEnvironmentVariable(named = "APPOINTMENT_TEST_JDBC_URL", matches = "jdbc:postgresql:.*")
class PostgresAppointmentRepositoryTest {
    private static final LocalDateTime CREATED = LocalDateTime.of(2025, 1, 6, 9, 0, 0, 987_654_321);

    @Autowired
    private AppointmentRepository repository;

    @Autowired
    private AppointmentRequestService service;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private UserAccountRepository accountRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Test
    void restoresIncompleteDraftsAndDistinguishesMissingEmptyAndOrderedValues() {
        Appointment draft = newDraft();
        repository.save(draft);
        assertRoundTrip(draft);

        draft.updateDraft(
                new AppointmentIntake(null, null, null, null),
                new ClinicalContext(null, null, null, null, List.of(), List.of("b", "a", "b")),
                new AppointmentPreferences(null, null, null, null, null),
                new ResourceRequirements(null), new TriageConsent(null, null),
                CREATED.plusNanos(1));
        repository.save(draft);
        assertRoundTrip(draft);

        draft.updateDraft(
                null, new ClinicalContext(null, null, List.of(), null, null, List.of()),
                null, new ResourceRequirements(Set.of()), null, CREATED.plusNanos(2));
        repository.save(draft);
        assertRoundTrip(draft);

        draft.updateDraft(
                null, new ClinicalContext(null, null, null, null, null, null),
                null, null, null, CREATED.plusNanos(3));
        repository.save(draft);
        assertRoundTrip(draft);
    }

    @Test
    void restoresInvalidRequestsAndClearsErrorsWhenReopened() {
        Appointment request = newDraft();
        String reference = "REQ-" + request.getAppointmentId();
        LocalDateTime submittedAt = CREATED.plusMinutes(1);
        request.submit(reference, submittedAt);
        request.markInvalid(new ValidationResult(List.of(
                new ValidationError("extra", "Second"),
                new ValidationError("extra", "First"),
                new ValidationError("extra", "Second"))), submittedAt);
        repository.save(request);

        Appointment restored = repository.findByRequestReference(reference).orElseThrow();
        assertThat(restored.snapshot()).isEqualTo(request.snapshot());
        assertThat(restored.getStatus()).isEqualTo(AppointmentStatus.INVALID);

        restored.reopenDraft(submittedAt.plusNanos(1));
        repository.save(restored);
        Appointment reopened = repository.findByRequestReference(reference).orElseThrow();
        assertThat(reopened.snapshot()).isEqualTo(restored.snapshot());
        assertThat(reopened.getStatus()).isEqualTo(AppointmentStatus.DRAFT);
        assertThat(reopened.getValidationErrors()).isEmpty();
    }

    @Test
    void restoresProposalsConfirmationsAndTerminalStates() {
        for (AppointmentStatus terminalStatus : List.of(
                AppointmentStatus.CANCELLED, AppointmentStatus.RESCHEDULED,
                AppointmentStatus.COMPLETED, AppointmentStatus.NO_SHOW)) {
            Appointment appointment = newDraft();
            LocalDateTime start = CREATED.plusDays(2).plusHours(1);
            LocalDateTime end = start.plusMinutes(30).plusNanos(10);
            appointment.updateDraft(
                    new AppointmentIntake(VisitType.CONSULTATION, "Synthetic visit", null, null),
                    new ClinicalContext(30, null, List.of("condition B", "condition A"),
                            true, List.of("medication B", "medication A"), List.of()),
                    new AppointmentPreferences("doctor", "facility", start.toLocalDate(),
                            start.toLocalTime(), end.toLocalTime()),
                    new ResourceRequirements(Set.of(ResourceType.DOCTOR)), new TriageConsent(true, true), CREATED);
            appointment.submit("REQ-" + appointment.getAppointmentId(), CREATED);
            appointment.markValidated(new ValidationResult(List.of()), CREATED);
            appointment.startTriage(CREATED);
            appointment.markReadyForProposal(CREATED);
            appointment.proposeAppointment(
                    new AppointmentProposal(new TimeSlot(start, end), "doctor", null, null, "facility"),
                    CREATED);
            repository.save(appointment);
            assertRoundTrip(appointment);

            appointment.acceptProposal(CREATED);
            String number = "APT-" + appointment.getAppointmentId();
            appointment.confirm(number, "reservation", CREATED);
            repository.save(appointment);
            assertThat(repository.findByAppointmentNumber(number).orElseThrow().snapshot())
                    .isEqualTo(appointment.snapshot());

            switch (terminalStatus) {
                case CANCELLED -> appointment.cancel("Synthetic reason", CREATED.plusNanos(1), Duration.ofHours(24));
                case RESCHEDULED -> appointment.markRescheduled(
                        "replacement", CREATED.plusNanos(1), Duration.ofHours(24));
                case COMPLETED -> appointment.complete(start);
                case NO_SHOW -> appointment.markNoShow(end);
                default -> throw new AssertionError(terminalStatus);
            }
            repository.save(appointment);
            assertRoundTrip(appointment);
        }
    }

    @Test
    void applicationServiceUsesPostgresAndEnforcesPatientOwnership() {
        AuthenticatedUser owner = patientUser();
        Appointment draft = service.createDraft(owner);
        AppointmentIntake intake = new AppointmentIntake(null, "Synthetic draft", null, null);
        Appointment updated = service.updateDraft(owner, draft.getAppointmentId(),
                new UpdateAppointmentDraftCommand(intake, null, null, null, null));

        assertThat(service.getMyAppointment(owner, draft.getAppointmentId()).snapshot())
                .isEqualTo(updated.snapshot());
        assertThat(repository.findByPatientId(owner.holderId())).extracting(Appointment::snapshot)
                .containsExactly(updated.snapshot());
        assertThat(repository.findAll()).extracting(Appointment::getAppointmentId)
                .contains(draft.getAppointmentId());
        assertThat(repository.findByRequestReference(" ")).isEmpty();
        assertThat(repository.findByAppointmentNumber(null)).isEmpty();
        assertThatThrownBy(() -> service.getMyAppointment(patientUser(), draft.getAppointmentId()))
                .isInstanceOf(AppointmentNotFoundException.class);
    }

    @Test
    void submitsValidDraftAndRejectsSubmittingItAgain() {
        AuthenticatedUser owner = activePatient("0123456789");
        Appointment draft = service.createDraft(owner);
        String appointmentId = draft.getAppointmentId();
        service.updateDraft(owner, appointmentId, submissionDetails("Synthetic visit"));

        Appointment submitted = service.submitRequest(owner, appointmentId);

        assertThat(submitted.getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        assertThat(submitted.getRequestReference()).startsWith("REQ-");
        assertThat(submitted.getValidationErrors()).isEmpty();
        assertRoundTrip(submitted);

        assertThatThrownBy(() -> service.submitRequest(owner, appointmentId))
                .isInstanceOf(IllegalStateException.class);
        assertRoundTrip(submitted);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "UNANSWERED", value = {
            "CONSULTATION, true, AWAITING_PROPOSAL",
            "CONSULTATION, UNANSWERED, VALIDATED",
            "CONSULTATION, false, REFERRED_TO_CLINICAL_STAFF",
            "FOLLOW_UP, true, AWAITING_PROPOSAL",
            "FOLLOW_UP, UNANSWERED, VALIDATED",
            "FOLLOW_UP, false, REFERRED_TO_CLINICAL_STAFF"
    })
    void verifiesConsentRoutingForSymptomBasedRequests(
            VisitType visitType, Boolean consent, AppointmentStatus expected) {
        AuthenticatedUser owner = activePatient("0123456789");
        String appointmentId = service.createDraft(owner).getAppointmentId();
        service.updateDraft(owner, appointmentId, submissionDetails(
                new AppointmentIntake(visitType, "Synthetic visit", null, null),
                new ClinicalContext(30, null, null, false, null, null), new TriageConsent(consent, true)));

        Appointment submitted = service.submitRequest(owner, appointmentId);

        assertThat(submitted.getStatus()).isEqualTo(expected);
        assertThat(submitted.getValidationErrors()).isEmpty();
        assertRoundTrip(submitted);
        LocalDateTime time = submitted.getUpdatedAt();
        assertThatThrownBy(() -> submitted.markReadyForProposal(time)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> submitted.startTriage(time)).isInstanceOf(IllegalStateException.class);
        assertThat(submitted.getStatus()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "UNANSWERED", value = {
            "LAB, UNANSWERED", "LAB, false", "LAB, true",
            "IMMUNIZATION, UNANSWERED", "IMMUNIZATION, false", "IMMUNIZATION, true",
            "PROCEDURE, UNANSWERED", "PROCEDURE, false", "PROCEDURE, true"
    })
    void plannedServicesCanBypassTriageAndRetainOptionalClinicalData(VisitType visitType, Boolean consent) {
        AuthenticatedUser owner = activePatient("0123456789");
        String appointmentId = service.createDraft(owner).getAppointmentId();
        AppointmentIntake intake = new AppointmentIntake(visitType, "Synthetic planned visit",
                consent == null ? null : "Synthetic symptom", consent == null ? null : "Synthetic duration");
        ClinicalContext clinical = consent == null ? null
                : new ClinicalContext(null, null, List.of(), null, null, List.of("synthetic allergy"));
        service.updateDraft(owner, appointmentId, submissionDetails(intake, clinical, new TriageConsent(consent, true)));

        Appointment submitted = service.submitRequest(owner, appointmentId);

        assertThat(submitted.getStatus()).isEqualTo(AppointmentStatus.VALIDATED);
        assertThat(submitted.getIntake()).isEqualTo(intake);
        assertThat(submitted.getClinicalContext()).isEqualTo(clinical);
        assertThat(submitted.getResourceRequirements()).isNull();
        assertRoundTrip(submitted);
        LocalDateTime time = submitted.getUpdatedAt();
        assertThatThrownBy(() -> submitted.startTriage(time)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> submitted.referToClinicalStaff(time)).isInstanceOf(IllegalStateException.class);
        submitted.markReadyForProposal(time);
        assertThat(submitted.getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        repository.save(submitted);
        assertRoundTrip(submitted);
    }

    @ParameterizedTest
    @EnumSource(value = VisitType.class, names = {"LAB", "IMMUNIZATION", "PROCEDURE"})
    void plannedServicesRejectInconsistentOptionalClinicalData(VisitType visitType) {
        AuthenticatedUser owner = activePatient("0123456789");
        String appointmentId = service.createDraft(owner).getAppointmentId();
        service.updateDraft(owner, appointmentId, submissionDetails(
                new AppointmentIntake(visitType, "Synthetic planned visit", null, null),
                new ClinicalContext(null, null, null, false, List.of("synthetic medication"), null),
                new TriageConsent(false, true)));

        Appointment submitted = service.submitRequest(owner, appointmentId);

        assertThat(submitted.getStatus()).isEqualTo(AppointmentStatus.INVALID);
        assertThat(submitted.getValidationErrors()).extracting(ValidationError::field)
                .containsExactly("currentMedications");
        assertThatThrownBy(() -> submitted.markReadyForProposal(submitted.getUpdatedAt()))
                .isInstanceOf(IllegalStateException.class);
        assertRoundTrip(submitted);
    }

    @ParameterizedTest
    @EnumSource(VisitType.class)
    void informationConfirmationRemainsRequiredForEveryVisitType(VisitType visitType) {
        AuthenticatedUser owner = activePatient("0123456789");
        String appointmentId = service.createDraft(owner).getAppointmentId();
        service.updateDraft(owner, appointmentId, submissionDetails(
                new AppointmentIntake(visitType, "Synthetic visit", null, null),
                new ClinicalContext(30, null, null, false, null, null), new TriageConsent(false, null)));

        Appointment submitted = service.submitRequest(owner, appointmentId);

        assertThat(submitted.getStatus()).isEqualTo(AppointmentStatus.INVALID);
        assertThat(submitted.getValidationErrors()).extracting(ValidationError::field)
                .containsExactly("triageConsent");
        assertRoundTrip(submitted);
    }

    @ParameterizedTest
    @EnumSource(value = VisitType.class, names = {"CONSULTATION", "FOLLOW_UP"})
    void symptomBasedRequestsStillRequireClinicalContext(VisitType visitType) {
        AuthenticatedUser owner = activePatient("0123456789");
        String appointmentId = service.createDraft(owner).getAppointmentId();
        service.updateDraft(owner, appointmentId, submissionDetails(
                new AppointmentIntake(visitType, "Synthetic visit", null, null),
                null, new TriageConsent(true, true)));

        Appointment submitted = service.submitRequest(owner, appointmentId);

        assertThat(submitted.getStatus()).isEqualTo(AppointmentStatus.INVALID);
        assertThat(submitted.getValidationErrors()).extracting(ValidationError::field)
                .containsExactly("clinicalContext");
        assertRoundTrip(submitted);
    }

    @ParameterizedTest
    @CsvSource({
            "false, true, reasonForVisit",
            "true, false, phoneNumber",
            "false, false, 'reasonForVisit,phoneNumber'"
    })
    void savesAllValidationErrors(boolean validIntake, boolean validContact, String expectedFields) {
        AuthenticatedUser owner = activePatient(validContact ? "0123456789" : "invalid");
        String appointmentId = service.createDraft(owner).getAppointmentId();
        service.updateDraft(owner, appointmentId, submissionDetails(validIntake ? "Synthetic visit" : null));

        Appointment submitted = service.submitRequest(owner, appointmentId);

        assertThat(submitted.getStatus()).isEqualTo(AppointmentStatus.INVALID);
        assertThat(submitted.getValidationErrors()).extracting(ValidationError::field)
                .containsExactly(expectedFields.split(","));
        assertRoundTrip(submitted);

        Appointment stored = repository.findById(appointmentId).orElseThrow();
        assertThatThrownBy(() -> stored.startTriage(stored.getUpdatedAt()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void keepsRequestReferenceWhenCorrectingAndResubmitting() {
        AuthenticatedUser owner = activePatient("0123456789");
        String appointmentId = service.createDraft(owner).getAppointmentId();
        Appointment invalid = service.submitRequest(owner, appointmentId);
        assertThat(invalid.getStatus()).isEqualTo(AppointmentStatus.INVALID);
        assertThat(invalid.getValidationErrors()).isNotEmpty();
        String requestReference = invalid.getRequestReference();
        assertThat(requestReference).startsWith("REQ-");

        Appointment reopened = service.reopenDraft(owner, appointmentId);
        assertThat(reopened.getStatus()).isEqualTo(AppointmentStatus.DRAFT);
        assertThat(reopened.getValidationErrors()).isEmpty();
        assertThat(reopened.getRequestReference()).isEqualTo(requestReference);
        assertRoundTrip(reopened);
        service.updateDraft(owner, appointmentId, submissionDetails("Corrected synthetic visit"));

        Appointment corrected = service.submitRequest(owner, appointmentId);

        assertThat(corrected.getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        assertThat(corrected.getRequestReference()).isEqualTo(requestReference);
        assertThat(corrected.getValidationErrors()).isEmpty();
        assertRoundTrip(corrected);
    }

    @Test
    void rejectsSubmissionByAnotherPatientOrNonPatientPrincipal() {
        AuthenticatedUser owner = activePatient("0123456789");
        Appointment draft = service.createDraft(owner);
        AuthenticatedUser anotherPatient = activePatient("0123456789");
        AuthenticatedUser nonPatient = new AuthenticatedUser(owner.accountId(), AccountHolderType.STAFF,
                owner.holderId(), Set.of(UserRole.OFFICE_STAFF));

        assertThatThrownBy(() -> service.submitRequest(anotherPatient, draft.getAppointmentId()))
                .isInstanceOf(AppointmentNotFoundException.class);
        assertRoundTrip(draft);
        assertSubmissionDenied(nonPatient, draft);
    }

    @Test
    void rejectsSubmissionWhenAccountIsMissing() {
        AuthenticatedUser owner = patientUser();
        assertSubmissionDenied(owner, service.createDraft(owner));
    }

    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = {"LOCKED", "DISABLED"})
    void rejectsSubmissionWhenAccountIsInactive(AccountStatus status) {
        AuthenticatedUser owner = patientUser();
        UserAccount account = staffOrPatientAccount(owner, AccountHolderType.PATIENT, owner.holderId(),
                UserRole.PATIENT);
        if (status == AccountStatus.LOCKED) {
            account.lock();
        } else {
            account.disable();
        }
        when(accountRepository.findById(owner.accountId())).thenReturn(Optional.of(account));

        assertSubmissionDenied(owner, service.createDraft(owner));
    }

    @ParameterizedTest
    @CsvSource({
            "PATIENT, PATIENT, false",
            "STAFF, PATIENT, true",
            "PATIENT, OFFICE_STAFF, true"
    })
    void rejectsSubmissionWhenAccountIdentityOrRoleDoesNotMatch(
            AccountHolderType holderType, UserRole role, boolean sameHolder) {
        AuthenticatedUser owner = patientUser();
        String holderId = sameHolder ? owner.holderId() : UUID.randomUUID().toString();
        UserAccount account = staffOrPatientAccount(owner, holderType, holderId, role);
        when(accountRepository.findById(owner.accountId())).thenReturn(Optional.of(account));

        assertSubmissionDenied(owner, service.createDraft(owner));
    }

    private void assertSubmissionDenied(AuthenticatedUser user, Appointment draft) {
        assertThatThrownBy(() -> service.submitRequest(user, draft.getAppointmentId()))
                .isInstanceOf(AppointmentAccessDeniedException.class);
        assertRoundTrip(draft);
    }

    private AuthenticatedUser activePatient(String phoneNumber) {
        AuthenticatedUser owner = patientUser();
        UserAccount account = staffOrPatientAccount(owner, AccountHolderType.PATIENT, owner.holderId(),
                UserRole.PATIENT);
        when(accountRepository.findById(owner.accountId())).thenReturn(Optional.of(account));
        when(patientRepository.findById(owner.holderId())).thenReturn(Optional.of(
                new Patient(owner.holderId(), "Synthetic Patient", account.getEmail(), phoneNumber, null, null)));
        return owner;
    }

    private static UserAccount staffOrPatientAccount(
            AuthenticatedUser principal, AccountHolderType holderType, String holderId, UserRole role) {
        return new UserAccount(principal.accountId(), holderType, holderId,
                "patient@example.test", "unused-test-hash", Set.of(role));
    }

    private static UpdateAppointmentDraftCommand submissionDetails(String reason) {
        return submissionDetails(new AppointmentIntake(VisitType.CONSULTATION, reason, null, null),
                new ClinicalContext(30, null, List.of(), false, List.of(), List.of()), new TriageConsent(true, true));
    }

    private static UpdateAppointmentDraftCommand submissionDetails(
            AppointmentIntake intake, ClinicalContext clinical, TriageConsent consent) {
        LocalDate date = LocalDate.now().plusDays(7).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        return new UpdateAppointmentDraftCommand(intake, clinical,
                new AppointmentPreferences(null, null, date, LocalTime.of(10, 0), LocalTime.of(10, 30)),
                null, consent);
    }

    @Test
    void rejectsAStaleUpdateFromAnOverlappingTransaction() {
        Appointment draft = newDraft();
        updateAllergies(draft, "original");
        repository.save(draft);

        TransactionTemplate first = new TransactionTemplate(transactionManager);
        TransactionTemplate second = new TransactionTemplate(transactionManager);
        second.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> first.executeWithoutResult(ignored -> {
            Appointment stale = repository.findById(draft.getAppointmentId()).orElseThrow();

            second.executeWithoutResult(inner -> {
                Appointment winner = repository.findById(draft.getAppointmentId()).orElseThrow();
                updateAllergies(winner, "winner");
                repository.save(winner);
            });

            updateAllergies(stale, "stale");
            repository.save(stale);
        })).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(repository.findById(draft.getAppointmentId()).orElseThrow().getClinicalContext().allergies())
                .containsExactly("winner");
    }

    private static void updateAllergies(Appointment draft, String allergy) {
        ClinicalContext context = new ClinicalContext(null, null, null, null, null, List.of(allergy));
        draft.updateDraft(null, context, null, null, null, CREATED.plusNanos(1));
    }

    private void assertRoundTrip(Appointment expected) {
        assertThat(repository.findById(expected.getAppointmentId()).orElseThrow().snapshot())
                .isEqualTo(expected.snapshot());
    }

    private static Appointment newDraft() {
        return Appointment.createDraft(UUID.randomUUID().toString(), UUID.randomUUID().toString(), CREATED);
    }

    private static AuthenticatedUser patientUser() {
        return new AuthenticatedUser(UUID.randomUUID().toString(), AccountHolderType.PATIENT,
                UUID.randomUUID().toString(), Set.of(UserRole.PATIENT));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = {AppointmentJpaRepository.class, TriageAssessmentJpaRepository.class,
            ResourceReservationJpaRepository.class, FacilityJpaRepository.class, PatientJpaRepository.class,
            NotificationJpaRepository.class})
    @Import({AppointmentMapper.class, PostgresAppointmentRepository.class, AppointmentRequestService.class,
            DemoEmergencyCriteria.class,
            AppointmentSchedulingService.class, AutomaticAppointmentProposalService.class, AppointmentTriageService.class,
            PostgresTriageAssessmentRepository.class, TriageAssessmentMapper.class, MockTriageEngine.class,
            DomainServiceConfig.class, AppointmentBookingService.class, PostgresBookingLocks.class,
            PostgresResourceReservationRepository.class, ResourceReservationMapper.class,
            PostgresFacilityRepository.class, PostgresRoomRepository.class, PostgresWorkingScheduleRepository.class,
            FacilityMapper.class, RoomMapper.class, WorkingScheduleMapper.class,
            NotificationAlerts.class, NotificationMapper.class, PostgresNotificationRepository.class,
            PostgresReminderSettingsRepository.class})
    static class Config {
        @Bean
        DataSource dataSource() {
            DriverManagerDataSource source = new DriverManagerDataSource(System.getenv("APPOINTMENT_TEST_JDBC_URL"));
            source.setUsername(System.getenv().getOrDefault("APPOINTMENT_TEST_DB_USER", "postgres"));
            source.setPassword(System.getenv().getOrDefault("APPOINTMENT_TEST_DB_PASSWORD", ""));
            return source;
        }

        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource source) throws SQLException {
            String schema = "appointment_test_" + UUID.randomUUID().toString().replace("-", "");
            try (var connection = source.getConnection(); var statement = connection.createStatement()) {
                statement.execute("create schema " + schema);
            }

            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(source);
            factory.setPackagesToScan(AppointmentJpaEntity.class.getPackageName(),
                    TriageAssessmentJpaEntity.class.getPackageName(), ResourceReservationJpaEntity.class.getPackageName(),
                    FacilityJpaEntity.class.getPackageName(), PatientJpaEntity.class.getPackageName(),
                    NotificationJpaEntity.class.getPackageName());
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.setJpaPropertyMap(Map.of("hibernate.default_schema", schema, "hibernate.hbm2ddl.auto", "update",
                    "hibernate.hbm2ddl.halt_on_error", true));
            return factory;
        }

        @Bean
        JpaTransactionManager transactionManager(EntityManagerFactory factory) {
            return new JpaTransactionManager(factory);
        }

        @Bean
        UserAccountRepository userAccountRepository() {
            return mock(UserAccountRepository.class);
        }

        @Bean
        PatientRepository patientRepository() {
            return mock(PatientRepository.class);
        }

        @Bean
        SlotGenerationService slotGenerationService() {
            return mock(SlotGenerationService.class);
        }

        @Bean
        StaffRepository staffRepository() {
            return mock(StaffRepository.class);
        }
    }
}
