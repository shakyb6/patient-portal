package com.patientportal.infrastructure.persistence.postgres.resource;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.model.Room;
import com.patientportal.domain.resource.model.WorkingPeriod;
import com.patientportal.domain.resource.model.WorkingSchedule;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.repository.WorkingScheduleRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.adapter.PostgresFacilityRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.adapter.PostgresRoomRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.adapter.PostgresWorkingScheduleRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.entity.FacilityJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.FacilityMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.RoomMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.WorkingScheduleMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.repository.FacilityJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.staff.adapter.PostgresStaffRepository;
import com.patientportal.infrastructure.persistence.postgres.staff.entity.StaffJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.staff.mapper.StaffMapper;
import com.patientportal.infrastructure.persistence.postgres.staff.repository.StaffJpaRepository;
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
import org.springframework.core.NestedExceptionUtils;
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
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.TUESDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringJUnitConfig(PostgresResourceRepositoryTest.Config.class)
@EnabledIfEnvironmentVariable(named = "APPOINTMENT_TEST_JDBC_URL", matches = "jdbc:postgresql:.*")
class PostgresResourceRepositoryTest {
    private static final WorkingPeriod MORNING = new WorkingPeriod(
            MONDAY, LocalTime.parse("09:00:00.000000001"), LocalTime.parse("09:00:00.000000002"));
    private static final WorkingPeriod AFTERNOON = new WorkingPeriod(
            MONDAY, LocalTime.parse("14:00:00.999999998"), LocalTime.parse("14:00:00.999999999"));
    private static final WorkingPeriod NEXT_DAY = new WorkingPeriod(TUESDAY, LocalTime.of(9, 0), LocalTime.of(15, 0));

    @Autowired
    private FacilityRepository facilities;
    @Autowired
    private RoomRepository rooms;
    @Autowired
    private WorkingScheduleRepository schedules;
    @Autowired
    private StaffRepository staff;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void looksUpCatalogEntriesAndPreservesNamesAndMembershipOnDeactivation() {
        Facility facility = newFacility();
        Room room = Room.create(newId(), "Consultation room", facility);
        rooms.save(room);

        assertFacility(facilities.findById(facility.getFacilityId()).orElseThrow(), facility);
        assertRoom(rooms.findById(room.getRoomId()).orElseThrow(), room);
        assertThat(facilities.findById(newId())).isEmpty();
        assertThat(rooms.findById(newId())).isEmpty();

        facilities.save(facility.deactivate());
        assertRoom(rooms.findById(room.getRoomId()).orElseThrow(), room);
        rooms.save(room.deactivate());
        facilities.save(facility.deactivate());
        rooms.save(room.deactivate());

        assertFacility(facilities.findById(facility.getFacilityId()).orElseThrow(), facility.deactivate());
        assertRoom(rooms.findById(room.getRoomId()).orElseThrow(), room.deactivate());
    }

    @Test
    void rejectsCatalogChangesAndStaleReactivation() {
        Facility facility = newFacility();
        Facility other = newFacility();
        Room room = Room.create(newId(), "Consultation room", facility);
        rooms.save(room);
        facilities.save(facility.deactivate());
        rooms.save(room.deactivate());

        assertThatThrownBy(() -> facilities.save(facility)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> rooms.save(room)).isInstanceOf(IllegalArgumentException.class);
        Facility renamed = Facility.restore(facility.getFacilityId(), "Another clinic", false);
        Room renamedRoom = Room.restore(room.getRoomId(), "Another room", facility.getFacilityId(), false);
        Room moved = Room.restore(room.getRoomId(), room.getName(), other.getFacilityId(), false);
        assertThatThrownBy(() -> facilities.save(renamed)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> rooms.save(renamedRoom)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> rooms.save(moved)).isInstanceOf(IllegalArgumentException.class);
        assertFacility(facilities.findById(facility.getFacilityId()).orElseThrow(), facility.deactivate());
        assertRoom(rooms.findById(room.getRoomId()).orElseThrow(), room.deactivate());
    }

    @Test
    void rejectsMissingFacilityInAdapterAndAtTheDatabase() {
        Room orphan = Room.create(newId(), "Consultation room", Facility.create(newId(), "Unstored clinic"));
        assertThatThrownBy(() -> rooms.save(orphan)).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> transaction().executeWithoutResult(ignored -> entityManager.createNativeQuery("""
                insert into {h-schema}rooms (room_id, facility_id, name, active, version)
                values (:roomId, :facilityId, 'Synthetic orphan', true, 0)
                """).setParameter("roomId", orphan.getRoomId()).setParameter("facilityId", orphan.getFacilityId())
                .executeUpdate())).satisfies(failure -> assertSqlState(failure, "23503"));
        assertThat(rooms.findById(orphan.getRoomId())).isEmpty();
    }

    @Test
    void roundTripsAllFourResourceTypesWithoutChangingStaffRecords() {
        String sharedId = newId();
        Facility facility = Facility.create(sharedId, "Main clinic");
        Room room = Room.create(sharedId, "Consultation room", facility);
        Staff doctor = newStaff(sharedId, StaffType.DOCTOR);
        Staff nurse = newStaff(newId(), StaffType.NURSE);
        nurse.deactivate();
        facilities.save(facility);
        rooms.save(room);
        staff.save(doctor);
        staff.save(nurse);

        List<WorkingSchedule> expected = List.of(
                WorkingSchedule.forFacility(facility, List.of(AFTERNOON, MORNING, NEXT_DAY)),
                WorkingSchedule.forRoom(room, List.of(MORNING)),
                WorkingSchedule.forStaff(doctor, List.of(NEXT_DAY)),
                WorkingSchedule.forStaff(nurse, List.of(AFTERNOON)));

        for (WorkingSchedule schedule : expected) {
            schedules.save(schedule);
            WorkingSchedule loaded = reload(schedule);
            assertThat(loaded.getResource()).isEqualTo(schedule.getResource());
            assertThat(loaded.getPeriods()).containsExactlyElementsOf(schedule.getPeriods());
            assertThatThrownBy(() -> loaded.getPeriods().clear()).isInstanceOf(UnsupportedOperationException.class);
        }
        assertStaff(staff.findById(doctor.getStaffId()).orElseThrow(), doctor);
        assertStaff(staff.findById(nurse.getStaffId()).orElseThrow(), nurse);
    }

    @Test
    void distinguishesEmptyAndMissingSchedulesAndReplacesPeriods() {
        Facility facility = newFacility();
        WorkingSchedule original = WorkingSchedule.forFacility(facility, List.of());
        assertThat(schedules.findByResource(original.getResource())).isEmpty();
        schedules.save(original);
        assertThat(reload(original).getPeriods()).isEmpty();

        WorkingSchedule replacement = reload(original).replacePeriods(List.of(AFTERNOON, MORNING));
        schedules.save(replacement);
        schedules.save(replacement);
        assertThat(reload(original).getPeriods()).containsExactly(AFTERNOON, MORNING);

        facilities.save(facility.deactivate());
        assertThat(reload(original).getPeriods()).containsExactly(AFTERNOON, MORNING);
        schedules.save(reload(original).replacePeriods(List.of()));
        assertThat(reload(original).getResource()).isEqualTo(original.getResource());
        assertThat(reload(original).getPeriods()).isEmpty();
    }

    @Test
    void rejectsDuplicateTypedResourceKeyInTheDatabase() {
        WorkingSchedule schedule = WorkingSchedule.forFacility(newFacility(), List.of(MORNING));
        schedules.save(schedule);

        assertThatThrownBy(() -> transaction().executeWithoutResult(ignored -> entityManager.createNativeQuery("""
                insert into {h-schema}working_schedules (resource_type, resource_id, version)
                values ('FACILITY', :id, 0)
                """).setParameter("id", schedule.getResource().resourceId()).executeUpdate()))
                .satisfies(failure -> assertSqlState(failure, "23505"));
        assertThat(reload(schedule).getPeriods()).containsExactly(MORNING);
    }

    @ParameterizedTest
    @EnumSource(ResourceType.class)
    void rejectsSchedulesForMissingResources(ResourceType type) {
        ResourceReference missing = new ResourceReference(type, newId());
        assertThatThrownBy(() -> schedules.save(WorkingSchedule.restore(missing, List.of())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(schedules.findByResource(missing)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = StaffType.class, names = {"NURSE", "OFFICE_STAFF"})
    void rejectsMismatchedStaffTypes(StaffType type) {
        Staff member = newStaff(newId(), type);
        staff.save(member);
        ResourceReference doctor = new ResourceReference(ResourceType.DOCTOR, member.getStaffId());

        assertThatThrownBy(() -> schedules.save(WorkingSchedule.restore(doctor, List.of(MORNING))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(schedules.findByResource(doctor)).isEmpty();
        assertStaff(staff.findById(member.getStaffId()).orElseThrow(), member);
    }

    @Test
    void rejectsPersistedOverlappingPeriodsOnRestore() {
        WorkingSchedule schedule = WorkingSchedule.forFacility(newFacility(), List.of(AFTERNOON, MORNING));
        schedules.save(schedule);
        transaction().executeWithoutResult(ignored -> entityManager.createNativeQuery("""
                update {h-schema}working_schedule_periods set start_nanos = :start, end_nanos = :end
                where resource_type = 'FACILITY' and resource_id = :id and period_position = 0
                """).setParameter("start", MORNING.startTime().toNanoOfDay())
                .setParameter("end", MORNING.endTime().toNanoOfDay())
                .setParameter("id", schedule.getResource().resourceId()).executeUpdate());

        assertThatThrownBy(() -> reload(schedule)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("overlap");
    }

    @Test
    void failedPeriodWriteRollsBackTheWholeScheduleReplacement() {
        WorkingSchedule schedule = WorkingSchedule.forFacility(newFacility(), List.of(AFTERNOON, MORNING));
        schedules.save(schedule);

        assertThatThrownBy(() -> transaction().executeWithoutResult(ignored -> {
            entityManager.createNativeQuery("""
                    alter table {h-schema}working_schedule_periods add constraint reject_fixture_period
                    check (start_nanos <> %d) not valid
                    """.formatted(NEXT_DAY.startTime().toNanoOfDay())).executeUpdate();
            schedules.save(reload(schedule).replacePeriods(List.of(NEXT_DAY)));
        })).satisfies(failure -> assertSqlState(failure, "23514"));

        assertThat(reload(schedule).getPeriods()).containsExactly(AFTERNOON, MORNING);
    }

    @Test
    void overlappingPeriodUpdatesCommitOnlyTheWinner() {
        WorkingSchedule schedule = WorkingSchedule.forFacility(newFacility(), List.of(MORNING));
        schedules.save(schedule);
        TransactionTemplate first = transaction();
        TransactionTemplate second = transaction();
        second.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> first.executeWithoutResult(ignored -> {
            WorkingSchedule stale = reload(schedule);
            second.executeWithoutResult(inner -> schedules.save(reload(schedule).replacePeriods(List.of(AFTERNOON))));
            schedules.save(stale.replacePeriods(List.of(NEXT_DAY, MORNING)));
        })).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(reload(schedule).getPeriods()).containsExactly(AFTERNOON);
    }

    private static void assertSqlState(Throwable failure, String sqlState) {
        assertThat(NestedExceptionUtils.getMostSpecificCause(failure)).isInstanceOfSatisfying(
                SQLException.class, sql -> assertThat(sql.getSQLState()).isEqualTo(sqlState));
    }

    private static void assertFacility(Facility actual, Facility expected) {
        assertThat(actual.getFacilityId()).isEqualTo(expected.getFacilityId());
        assertThat(actual.getName()).isEqualTo(expected.getName());
        assertThat(actual.isActive()).isEqualTo(expected.isActive());
    }

    private static void assertRoom(Room actual, Room expected) {
        assertThat(actual.getRoomId()).isEqualTo(expected.getRoomId());
        assertThat(actual.getName()).isEqualTo(expected.getName());
        assertThat(actual.getFacilityId()).isEqualTo(expected.getFacilityId());
        assertThat(actual.isActive()).isEqualTo(expected.isActive());
    }

    private static void assertStaff(Staff actual, Staff expected) {
        assertThat(actual.getStaffId()).isEqualTo(expected.getStaffId());
        assertThat(actual.getFullName()).isEqualTo(expected.getFullName());
        assertThat(actual.getEmail()).isEqualTo(expected.getEmail());
        assertThat(actual.getStaffType()).isEqualTo(expected.getStaffType());
        assertThat(actual.isActive()).isEqualTo(expected.isActive());
    }

    private Facility newFacility() {
        Facility facility = Facility.create(newId(), "Main clinic");
        facilities.save(facility);
        return facility;
    }

    private WorkingSchedule reload(WorkingSchedule schedule) {
        return schedules.findByResource(schedule.getResource()).orElseThrow();
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }

    private static Staff newStaff(String id, StaffType type) {
        return new Staff(id, "Synthetic staff", id + "@example.test", type);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = {FacilityJpaRepository.class, StaffJpaRepository.class})
    @Import({FacilityMapper.class, RoomMapper.class, WorkingScheduleMapper.class, StaffMapper.class,
            PostgresFacilityRepository.class, PostgresRoomRepository.class,
            PostgresWorkingScheduleRepository.class, PostgresStaffRepository.class})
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
            String schema = "resource_test_" + UUID.randomUUID().toString().replace("-", "");
            try (var connection = source.getConnection(); var statement = connection.createStatement()) {
                statement.execute("create schema " + schema);
            }

            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(source);
            factory.setPackagesToScan(FacilityJpaEntity.class.getPackageName(), StaffJpaEntity.class.getPackageName());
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
