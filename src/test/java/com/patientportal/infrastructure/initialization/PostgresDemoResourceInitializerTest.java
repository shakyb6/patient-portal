package com.patientportal.infrastructure.initialization;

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
import com.patientportal.infrastructure.persistence.postgres.identity.entity.UserAccountJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.identity.repository.UserAccountJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.adapter.PostgresFacilityRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.adapter.PostgresRoomRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.adapter.PostgresWorkingScheduleRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.entity.FacilityJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.FacilityMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.RoomMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.WorkingScheduleMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.repository.FacilityJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.repository.RoomJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.repository.WorkingScheduleJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.staff.adapter.PostgresStaffRepository;
import com.patientportal.infrastructure.persistence.postgres.staff.entity.StaffJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.staff.mapper.StaffMapper;
import com.patientportal.infrastructure.persistence.postgres.staff.repository.StaffJpaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.patientportal.domain.appointment.model.ResourceType.DOCTOR;
import static com.patientportal.domain.appointment.model.ResourceType.FACILITY;
import static com.patientportal.domain.appointment.model.ResourceType.NURSE;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringJUnitConfig(PostgresDemoResourceInitializerTest.Config.class)
@ActiveProfiles("dev")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@EnabledIfEnvironmentVariable(named = "APPOINTMENT_TEST_JDBC_URL", matches = "jdbc:postgresql:.*")
class PostgresDemoResourceInitializerTest {
    @Autowired
    private DemoResourceInitializer initializer;
    @Autowired
    private StaffRepository staff;
    @Autowired
    private FacilityRepository facilities;
    @Autowired
    private RoomRepository rooms;
    @Autowired
    private WorkingScheduleRepository schedules;
    @Autowired
    private StaffJpaRepository staffRows;
    @Autowired
    private FacilityJpaRepository facilityRows;
    @Autowired
    private RoomJpaRepository roomRows;
    @Autowired
    private WorkingScheduleJpaRepository scheduleRows;
    @Autowired
    private UserAccountJpaRepository accountRows;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void seedsAllResourceTypesAndVariedSchedulesWithoutClinicianAccountsOrDuplicates() {
        initializer.initialize();
        initializer.initialize();

        assertFixtureCounts();
        assertThat(staffRows.findAll()).extracting(StaffJpaEntity::getStaffType)
                .containsExactlyInAnyOrder(StaffType.DOCTOR, StaffType.DOCTOR, StaffType.NURSE, StaffType.NURSE);
        assertThat(room("DEMO-ROOM-1").getFacilityId()).isEqualTo("DEMO-FACILITY-1");
        assertThat(room("DEMO-ROOM-2").getFacilityId()).isEqualTo("DEMO-FACILITY-1");
        assertThat(room("DEMO-ROOM-3").getFacilityId()).isEqualTo("DEMO-FACILITY-2");
        assertThat(schedule(DOCTOR, "DEMO-DOCTOR-1").getPeriods().stream()
                .filter(period -> period.day() == DayOfWeek.MONDAY))
                .hasSize(2);
        assertThat(schedule(NURSE, "DEMO-NURSE-2").getPeriods()).extracting(WorkingPeriod::day)
                .contains(DayOfWeek.SATURDAY);
        assertThat(schedule(FACILITY, "DEMO-FACILITY-1").getPeriods()).isNotEmpty();
        assertThat(schedule(ROOM, "DEMO-ROOM-1").getPeriods()).isNotEmpty();
        assertThat(schedule(ROOM, "DEMO-ROOM-2").getPeriods()).isEmpty();
        assertThat(accountRows.count()).isZero();
    }

    @Test
    void fillsMissingFixturesAndPreservesCustomizedAndExplicitlyEmptySchedules() {
        Staff doctor = new Staff("DEMO-DOCTOR-1", "Local custom name", "doctor1@example.test", StaffType.DOCTOR);
        staff.save(doctor);
        WorkingPeriod customPeriod = new WorkingPeriod(DayOfWeek.FRIDAY, LocalTime.of(10, 15), LocalTime.of(11, 30));
        schedules.save(WorkingSchedule.forStaff(doctor, List.of(customPeriod)));
        Facility facility = Facility.create("DEMO-FACILITY-1", "Demo Main Clinic");
        facilities.save(facility);
        schedules.save(WorkingSchedule.forFacility(facility, List.of()));
        rooms.save(Room.create("DEMO-ROOM-1", "Demo Consultation Room", facility));

        initializer.initialize();
        initializer.initialize();

        assertFixtureCounts();
        assertThat(staff.findById(doctor.getStaffId()).orElseThrow().getFullName()).isEqualTo("Local custom name");
        assertThat(schedule(DOCTOR, doctor.getStaffId()).getPeriods()).containsExactly(customPeriod);
        assertThat(schedule(FACILITY, facility.getFacilityId()).getPeriods()).isEmpty();
        assertThat(schedule(ROOM, "DEMO-ROOM-1").getPeriods()).isNotEmpty();
    }

    @Test
    void skipsIdAndEmailCollisionsAndInactiveFixturesWithoutChangingExistingData() {
        staff.save(new Staff("DEMO-DOCTOR-1", "Existing office staff", "local@example.test", StaffType.OFFICE_STAFF));
        staff.save(new Staff("LOCAL-DOCTOR", "Existing doctor", "doctor2@example.test", StaffType.DOCTOR));
        Staff inactiveNurse = new Staff("DEMO-NURSE-1", "Local inactive nurse", "nurse1@example.test", StaffType.NURSE);
        inactiveNurse.deactivate();
        staff.save(inactiveNurse);
        facilities.save(Facility.create("DEMO-FACILITY-1", "Local clinic"));
        Facility local = Facility.create("LOCAL-FACILITY", "Local site");
        facilities.save(local);
        rooms.save(Room.create("DEMO-ROOM-3", "Demo Exam Room", local));

        initializer.initialize();

        assertThat(staff.findById("DEMO-DOCTOR-1").orElseThrow().getStaffType()).isEqualTo(StaffType.OFFICE_STAFF);
        assertThat(staff.findByEmail("doctor2@example.test").orElseThrow().getStaffId()).isEqualTo("LOCAL-DOCTOR");
        assertThat(staff.findById("DEMO-DOCTOR-2")).isEmpty();
        assertThat(staff.findById("DEMO-NURSE-1").orElseThrow().isActive()).isFalse();
        assertMissingSchedule(DOCTOR, "DEMO-DOCTOR-1");
        assertMissingSchedule(DOCTOR, "DEMO-DOCTOR-2");
        assertMissingSchedule(NURSE, "DEMO-NURSE-1");
        assertThat(schedule(NURSE, "DEMO-NURSE-2").getPeriods()).isNotEmpty();
        assertThat(facilities.findById("DEMO-FACILITY-1").orElseThrow().getName()).isEqualTo("Local clinic");
        assertMissingSchedule(FACILITY, "DEMO-FACILITY-1");
        assertThat(rooms.findById("DEMO-ROOM-1")).isEmpty();
        assertThat(rooms.findById("DEMO-ROOM-2")).isEmpty();
        assertThat(room("DEMO-ROOM-3").getFacilityId()).isEqualTo("LOCAL-FACILITY");
        assertMissingSchedule(ROOM, "DEMO-ROOM-3");
    }

    @Test
    void leavesInactiveCatalogEntriesAndTheirDependentsUnseeded() {
        Facility main = Facility.create("DEMO-FACILITY-1", "Demo Main Clinic");
        facilities.save(main);
        rooms.save(Room.create("DEMO-ROOM-1", "Demo Consultation Room", main).deactivate());
        facilities.save(Facility.create("DEMO-FACILITY-2", "Demo Annex Clinic").deactivate());

        initializer.initialize();

        assertThat(room("DEMO-ROOM-1").isActive()).isFalse();
        assertMissingSchedule(ROOM, "DEMO-ROOM-1");
        assertThat(schedule(ROOM, "DEMO-ROOM-2").getPeriods()).isEmpty();
        assertThat(facilities.findById("DEMO-FACILITY-2").orElseThrow().isActive()).isFalse();
        assertMissingSchedule(FACILITY, "DEMO-FACILITY-2");
        assertThat(rooms.findById("DEMO-ROOM-3")).isEmpty();
    }

    @Test
    void fillsMissingSpecializationOnlyForKnownDemoDoctors() {
        var missing = new Staff("DEMO-DOCTOR-1", "Existing name", "doctor1@example.test", StaffType.DOCTOR);
        missing.deactivate();
        staff.save(missing);
        staff.save(new Staff("DEMO-DOCTOR-2", "Another name", "doctor2@example.test",
                StaffType.DOCTOR, "Cardiology"));
        staff.save(new Staff("LOCAL-DOCTOR", "Local doctor", "local@example.test", StaffType.DOCTOR));

        initializer.initialize();
        initializer.initialize();

        var filled = staff.findById("DEMO-DOCTOR-1").orElseThrow();
        assertThat(filled.getSpecialization()).isEqualTo("Family Medicine");
        assertThat(filled.getFullName()).isEqualTo("Existing name");
        assertThat(filled.isActive()).isFalse();
        assertMissingSchedule(DOCTOR, "DEMO-DOCTOR-1");
        assertThat(staff.findById("DEMO-DOCTOR-2").orElseThrow().getSpecialization()).isEqualTo("Cardiology");
        assertThat(staff.findById("LOCAL-DOCTOR").orElseThrow().getSpecialization()).isNull();
        assertThat(staff.findActiveByType(StaffType.DOCTOR)).extracting(Staff::getStaffId)
                .containsExactlyInAnyOrder("DEMO-DOCTOR-2", "LOCAL-DOCTOR");
    }

    @Test
    void rollsBackTheWholeResourceSeedOnALateDatabaseFailure() {
        Facility local = Facility.create("LOCAL-FACILITY", "Local site");
        facilities.save(local);
        new TransactionTemplate(transactionManager).executeWithoutResult(ignored -> entityManager.createNativeQuery("""
                alter table {h-schema}working_schedule_periods add constraint reject_last_demo_room
                check (resource_id <> 'DEMO-ROOM-3')
                """).executeUpdate());

        assertThatThrownBy(initializer::initialize).satisfies(failure ->
                assertThat(NestedExceptionUtils.getMostSpecificCause(failure)).isInstanceOfSatisfying(SQLException.class,
                        sql -> assertThat(sql.getSQLState()).isEqualTo("23514")));

        assertThat(staffRows.count()).isZero();
        assertThat(facilityRows.count()).isEqualTo(1);
        assertThat(facilities.findById(local.getFacilityId())).isPresent();
        assertThat(roomRows.count()).isZero();
        assertThat(scheduleRows.count()).isZero();
    }

    private void assertFixtureCounts() {
        assertThat(staffRows.count()).isEqualTo(4);
        assertThat(facilityRows.count()).isEqualTo(2);
        assertThat(roomRows.count()).isEqualTo(3);
        assertThat(scheduleRows.count()).isEqualTo(9);
    }

    private Room room(String id) {
        return rooms.findById(id).orElseThrow();
    }

    private WorkingSchedule schedule(ResourceType type, String id) {
        return schedules.findByResource(new ResourceReference(type, id)).orElseThrow();
    }

    private void assertMissingSchedule(ResourceType type, String id) {
        assertThat(schedules.findByResource(new ResourceReference(type, id))).isEmpty();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = {
            FacilityJpaRepository.class, StaffJpaRepository.class, UserAccountJpaRepository.class
    })
    @Import({DemoResourceInitializer.class, PostgresStaffRepository.class, StaffMapper.class,
            PostgresFacilityRepository.class, FacilityMapper.class, PostgresRoomRepository.class, RoomMapper.class,
            PostgresWorkingScheduleRepository.class, WorkingScheduleMapper.class})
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
            String schema = "demo_resource_test_" + UUID.randomUUID().toString().replace("-", "");
            try (var connection = source.getConnection(); var statement = connection.createStatement()) {
                statement.execute("create schema " + schema);
            }
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(source);
            factory.setPackagesToScan(FacilityJpaEntity.class.getPackageName(), StaffJpaEntity.class.getPackageName(),
                    UserAccountJpaEntity.class.getPackageName());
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
