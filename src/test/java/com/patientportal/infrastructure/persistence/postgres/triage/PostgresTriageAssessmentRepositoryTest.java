package com.patientportal.infrastructure.persistence.postgres.triage;

import com.patientportal.application.appointment.AppointmentSchedulingService;
import com.patientportal.application.appointment.AutomaticAppointmentProposalService;
import com.patientportal.application.appointment.SlotGenerationService;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.policy.VisitSchedulingPolicy;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.service.AppointmentValidationService;
import com.patientportal.application.triage.AppointmentTriageService;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.triage.model.TriageAssessment;
import com.patientportal.domain.triage.model.TriageAssessmentStatus;
import com.patientportal.domain.triage.model.TriageAuditEvent;
import com.patientportal.domain.triage.model.TriageReasonCode;
import com.patientportal.domain.triage.model.TriageResult;
import com.patientportal.domain.triage.model.UrgencyBand;
import com.patientportal.domain.triage.model.UrgencyScore;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import com.patientportal.infrastructure.persistence.postgres.appointment.adapter.PostgresAppointmentRepository;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.appointment.mapper.AppointmentMapper;
import com.patientportal.infrastructure.persistence.postgres.appointment.repository.AppointmentJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.triage.adapter.PostgresTriageAssessmentRepository;
import com.patientportal.infrastructure.persistence.postgres.triage.entity.TriageAssessmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.triage.mapper.TriageAssessmentMapper;
import com.patientportal.infrastructure.persistence.postgres.triage.repository.TriageAssessmentJpaRepository;
import com.patientportal.infrastructure.triage.MockTriageEngine;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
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
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@SpringJUnitConfig(PostgresTriageAssessmentRepositoryTest.Config.class)
@EnabledIfEnvironmentVariable(named = "APPOINTMENT_TEST_JDBC_URL", matches = "jdbc:postgresql:.*")
class PostgresTriageAssessmentRepositoryTest {
    private static final Instant START = Instant.parse("2026-12-08T12:00:00.123456123Z");
    private static final TriageResult ZERO_URGENCY = new TriageResult(new UrgencyScore(0));

    @Autowired
    private TriageAssessmentRepository repository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void findsMultipleAssessmentsForOnlyTheRequestedAppointment() {
        String appointmentId = UUID.randomUUID().toString();
        TriageAssessment first = starting(appointmentId);
        TriageAssessment second = starting(appointmentId);
        TriageAssessment unrelated = starting(UUID.randomUUID().toString());
        repository.save(first);
        repository.save(second);
        repository.save(unrelated);

        assertThat(repository.findById(UUID.randomUUID().toString())).isEmpty();
        assertThat(repository.findByAppointmentId(UUID.randomUUID().toString())).isEmpty();
        assertThat(repository.findByAppointmentId(appointmentId))
                .extracting(TriageAssessment::getAssessmentId)
                .containsExactlyInAnyOrder(first.getAssessmentId(), second.getAssessmentId());
        assertSameState(reload(first), first);
    }

    @ParameterizedTest
    @EnumSource(TriageAssessmentStatus.class)
    void restoresEveryStateAndKeepsAuditOrderAndPrecision(TriageAssessmentStatus status) {
        TriageAssessment started = starting(UUID.randomUUID().toString());
        TriageAssessment pending = started.markPendingReview(TriageReasonCode.ASSESSMENT_UNAVAILABLE, START);
        TriageAssessment retried = pending.retry(START.plusNanos(1));
        TriageAssessment expected = switch (status) {
            case IN_PROGRESS -> retried;
            case PENDING_REVIEW -> pending;
            case COMPLETED -> retried.complete(ZERO_URGENCY, START.plusNanos(2));
            case REFERRED -> retried.refer(TriageReasonCode.REVIEW_REQUIRED, START.plusNanos(2));
        };
        repository.save(expected);

        TriageAssessment loaded = reload(expected);
        assertSameState(loaded, expected);
        if (status == TriageAssessmentStatus.COMPLETED) {
            assertThat(loaded.getResult()).contains(ZERO_URGENCY);
            assertThat(loaded.getResult().orElseThrow().urgencyBand()).isEqualTo(UrgencyBand.ROUTINE);
            assertThatThrownBy(() -> loaded.retry(START.plusSeconds(1))).isInstanceOf(IllegalStateException.class);
        } else {
            assertThat(loaded.getResult()).isEmpty();
        }
        assertSameState(reload(expected), expected);
    }

    @Test
    void updatesAReloadedAssessmentWithoutRewritingOrDuplicatingAuditEvents() {
        TriageAssessment started = starting(UUID.randomUUID().toString());
        repository.save(started);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        TriageAssessment pending = transaction.execute(ignored -> {
            TriageAssessment updated = reload(started)
                    .markPendingReview(TriageReasonCode.REVIEW_REQUIRED, START.plusNanos(1));
            repository.save(updated);
            repository.save(updated);
            return updated;
        });

        TriageAssessment loaded = reload(started);
        assertSameState(loaded, pending);
        assertThat(loaded.getAuditHistory()).extracting(entry -> entry.event())
                .containsExactly(TriageAuditEvent.STARTED, TriageAuditEvent.MARKED_PENDING_REVIEW);
        assertThatThrownBy(() -> loaded.retry(START)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> loaded.complete(ZERO_URGENCY, START.plusSeconds(1)))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> transaction.executeWithoutResult(ignored -> repository.save(started)))
                .isInstanceOf(IllegalArgumentException.class);
        assertSameState(reload(started), pending);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsAnOverlappingUpdateIncludingWhenOnlyTheAuditChanges(boolean auditOnly) {
        TriageAssessment started = starting(UUID.randomUUID().toString());
        repository.save(started);
        TransactionTemplate first = new TransactionTemplate(transactionManager);
        TransactionTemplate second = new TransactionTemplate(transactionManager);
        second.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        Instant when = START.plusSeconds(1);

        assertThatThrownBy(() -> first.executeWithoutResult(ignored -> {
            TriageAssessment stale = reload(started);
            second.executeWithoutResult(inner -> {
                TriageAssessment winner = reload(started).markPendingReview(TriageReasonCode.REVIEW_REQUIRED, when);
                repository.save(auditOnly ? winner.retry(when) : winner);
            });
            TriageAssessment loser = stale.markPendingReview(TriageReasonCode.ASSESSMENT_UNAVAILABLE, when);
            repository.save(auditOnly ? loser.retry(when) : loser);
        })).isInstanceOf(OptimisticLockingFailureException.class);

        TriageAssessment winner = started.markPendingReview(TriageReasonCode.REVIEW_REQUIRED, when);
        assertSameState(reload(started), auditOnly ? winner.retry(when) : winner);
    }

    private static TriageAssessment starting(String appointmentId) {
        return TriageAssessment.start(UUID.randomUUID().toString(), appointmentId, START);
    }

    private TriageAssessment reload(TriageAssessment assessment) {
        return repository.findById(assessment.getAssessmentId()).orElseThrow();
    }

    private static void assertSameState(TriageAssessment actual, TriageAssessment expected) {
        assertThat(actual.getAssessmentId()).isEqualTo(expected.getAssessmentId());
        assertThat(actual.getAppointmentId()).isEqualTo(expected.getAppointmentId());
        assertThat(actual.getStatus()).isEqualTo(expected.getStatus());
        assertThat(actual.getResult()).isEqualTo(expected.getResult());
        assertThat(actual.getAuditHistory()).containsExactlyElementsOf(expected.getAuditHistory());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = {TriageAssessmentJpaRepository.class, AppointmentJpaRepository.class})
    @Import({TriageAssessmentMapper.class, PostgresTriageAssessmentRepository.class,
            AppointmentMapper.class, PostgresAppointmentRepository.class,
            AppointmentTriageService.class, MockTriageEngine.class,
            AppointmentSchedulingService.class, AutomaticAppointmentProposalService.class})
    static class Config {
        @Bean
        SlotGenerationService slotGenerationService() {
            return mock(SlotGenerationService.class);
        }

        @Bean
        VisitSchedulingPolicy visitSchedulingPolicy() {
            return new VisitSchedulingPolicy();
        }

        @Bean
        ClinicSchedulingPolicy clinicSchedulingPolicy() {
            return new ClinicSchedulingPolicy();
        }

        @Bean
        AppointmentValidationService appointmentValidationService(AppointmentRepository appointments,
                                                                   ClinicSchedulingPolicy clinicPolicy) {
            return new AppointmentValidationService(mock(PatientRepository.class), appointments, clinicPolicy);
        }

        @Bean
        DataSource dataSource() {
            DriverManagerDataSource source = new DriverManagerDataSource(System.getenv("APPOINTMENT_TEST_JDBC_URL"));
            source.setUsername(System.getenv().getOrDefault("APPOINTMENT_TEST_DB_USER", "postgres"));
            source.setPassword(System.getenv().getOrDefault("APPOINTMENT_TEST_DB_PASSWORD", ""));
            return source;
        }

        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource source) throws SQLException {
            String schema = "triage_test_" + UUID.randomUUID().toString().replace("-", "");
            try (var connection = source.getConnection(); var statement = connection.createStatement()) {
                statement.execute("create schema " + schema);
            }

            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(source);
            factory.setPackagesToScan(TriageAssessmentJpaEntity.class.getPackageName(),
                    AppointmentJpaEntity.class.getPackageName());
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.setJpaPropertyMap(Map.of("hibernate.default_schema", schema, "hibernate.hbm2ddl.auto", "update",
                    "hibernate.hbm2ddl.halt_on_error", true));
            return factory;
        }

        @Bean
        JpaTransactionManager transactionManager(EntityManagerFactory factory) {
            return new JpaTransactionManager(factory);
        }
    }
}
