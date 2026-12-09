package com.patientportal.infrastructure.persistence.postgres.reservation;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.reservation.model.ResourceReservation;
import com.patientportal.domain.reservation.model.ResourceReservationStatus;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import com.patientportal.infrastructure.persistence.postgres.reservation.adapter.PostgresResourceReservationRepository;
import com.patientportal.infrastructure.persistence.postgres.reservation.entity.ResourceReservationJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.reservation.mapper.ResourceReservationMapper;
import com.patientportal.infrastructure.persistence.postgres.reservation.repository.ResourceReservationJpaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.patientportal.domain.appointment.model.ResourceType.DOCTOR;
import static com.patientportal.domain.appointment.model.ResourceType.FACILITY;
import static com.patientportal.domain.appointment.model.ResourceType.NURSE;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringJUnitConfig(PostgresResourceReservationRepositoryTest.Config.class)
@EnabledIfEnvironmentVariable(named = "APPOINTMENT_TEST_JDBC_URL", matches = "jdbc:postgresql:.*")
class PostgresResourceReservationRepositoryTest {
    private static final LocalDateTime RESERVED_AT = LocalDateTime.parse("2025-12-09T08:59:59.999999997");
    private static final TimeSlot SLOT = new TimeSlot(RESERVED_AT.plusNanos(1), RESERVED_AT.plusNanos(2));
    private static final LocalDateTime RELEASED_AT = RESERVED_AT.plusNanos(3);
    private static final Map<ResourceType, String> RESOURCES = Map.of(
            DOCTOR, "doctor-1", NURSE, "nurse-1", ROOM, "room-1", FACILITY, "facility-1");

    @Autowired
    private ResourceReservationRepository repository;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @PersistenceContext
    private EntityManager entityManager;

    @ParameterizedTest
    @EnumSource(ResourceReservationStatus.class)
    void roundTripsHistoricalSnapshotsAtExactNanosecondPrecision(ResourceReservationStatus status) {
        ResourceReservation reserved = reservation(status == ResourceReservationStatus.RESERVED
                ? Map.of(ROOM, "room-1") : RESOURCES);
        ResourceReservation expected = status == ResourceReservationStatus.RELEASED
                ? reserved.release(RELEASED_AT) : reserved;
        repository.save(expected);

        ResourceReservation loaded = reload(expected);

        assertSameState(loaded, expected);
        assertThat(loaded.getStatus()).isEqualTo(status);
        assertThatThrownBy(() -> loaded.getResourceIds().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(repository.findById(UUID.randomUUID().toString())).isEmpty();
    }

    @Test
    void savesAReleaseOnceAndAllowsIdenticalSaves() {
        ResourceReservation reserved = reservation(RESOURCES);
        repository.save(reserved);
        repository.save(reload(reserved));
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(ignored -> repository.save(reload(reserved).release(RELEASED_AT)));
        ResourceReservation released = reload(reserved);
        repository.save(released);

        assertSameState(reload(reserved), reserved.release(RELEASED_AT));
    }

    @Test
    void rejectsChangesToEachImmutableBookingField() {
        ResourceReservation reserved = reservation(RESOURCES);
        repository.save(reserved);
        String id = reserved.getReservationId();
        String appointmentId = reserved.getAppointmentId();
        TimeSlot otherSlot = new TimeSlot(SLOT.startTime(), SLOT.endTime().plusNanos(1));
        List<ResourceReservation> changedSnapshots = List.of(
                ResourceReservation.reserve(id, "another-appointment", SLOT, RESOURCES, RESERVED_AT),
                ResourceReservation.reserve(id, appointmentId, otherSlot, RESOURCES, RESERVED_AT),
                ResourceReservation.reserve(id, appointmentId, SLOT, Map.of(ROOM, "room-2"), RESERVED_AT),
                ResourceReservation.reserve(id, appointmentId, SLOT, RESOURCES, RESERVED_AT.minusNanos(1)));

        for (ResourceReservation changed : changedSnapshots) {
            assertThatThrownBy(() -> repository.save(changed)).isInstanceOf(IllegalArgumentException.class);
        }
        assertSameState(reload(reserved), reserved);
    }

    @Test
    void rejectsRemovingOrReplacingAStoredRelease() {
        ResourceReservation reserved = reservation(RESOURCES);
        ResourceReservation released = reserved.release(RELEASED_AT);
        repository.save(released);

        assertThatThrownBy(() -> repository.save(reserved)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.save(reserved.release(RELEASED_AT.plusNanos(1))))
                .isInstanceOf(IllegalArgumentException.class);
        assertSameState(reload(reserved), released);
    }

    @Test
    void rejectsPersistedReleaseBeforeReservationTime() {
        ResourceReservation reserved = reservation(RESOURCES);
        repository.save(reserved);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(ignored -> entityManager.createNativeQuery("""
                update {h-schema}resource_reservations
                set released_at = reserved_at, released_at_extra_nanos = reserved_at_extra_nanos - 1
                where reservation_id = :id
                """).setParameter("id", reserved.getReservationId()).executeUpdate());

        assertThatThrownBy(() -> reload(reserved)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Release timestamp");
    }

    @Test
    void overlappingReleasesKeepTheWinnerAndRejectTheStaleUpdate() {
        ResourceReservation reserved = reservation(RESOURCES);
        repository.save(reserved);
        TransactionTemplate first = new TransactionTemplate(transactionManager);
        TransactionTemplate second = new TransactionTemplate(transactionManager);
        second.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> first.executeWithoutResult(ignored -> {
            ResourceReservation stale = reload(reserved);
            second.executeWithoutResult(inner -> repository.save(reload(reserved).release(RELEASED_AT)));
            repository.save(stale.release(RELEASED_AT.plusNanos(1)));
        })).isInstanceOf(OptimisticLockingFailureException.class);

        assertSameState(reload(reserved), reserved.release(RELEASED_AT));
    }

    private static ResourceReservation reservation(Map<ResourceType, String> resources) {
        return ResourceReservation.reserve(UUID.randomUUID().toString(), UUID.randomUUID().toString(),
                SLOT, resources, RESERVED_AT);
    }

    private ResourceReservation reload(ResourceReservation reservation) {
        return repository.findById(reservation.getReservationId()).orElseThrow();
    }

    private static void assertSameState(ResourceReservation actual, ResourceReservation expected) {
        assertThat(actual.getReservationId()).isEqualTo(expected.getReservationId());
        assertThat(actual.getAppointmentId()).isEqualTo(expected.getAppointmentId());
        assertThat(actual.getTimeSlot()).isEqualTo(expected.getTimeSlot());
        assertThat(actual.getResourceIds()).isEqualTo(expected.getResourceIds());
        assertThat(actual.getReservedAt()).isEqualTo(expected.getReservedAt());
        assertThat(actual.getReleasedAt()).isEqualTo(expected.getReleasedAt());
        assertThat(actual.getStatus()).isEqualTo(expected.getStatus());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = ResourceReservationJpaRepository.class)
    @Import({ResourceReservationMapper.class, PostgresResourceReservationRepository.class})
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
            String schema = "reservation_test_" + UUID.randomUUID().toString().replace("-", "");
            try (var connection = source.getConnection(); var statement = connection.createStatement()) {
                statement.execute("create schema " + schema);
            }

            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(source);
            factory.setPackagesToScan(ResourceReservationJpaEntity.class.getPackageName());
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
