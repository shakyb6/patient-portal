package com.patientportal.infrastructure.persistence.postgres.reservation;

import com.patientportal.application.appointment.AppointmentSchedulingService;
import com.patientportal.application.appointment.SlotGenerationService;
import com.patientportal.config.DomainServiceConfig;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentPreferences;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.reservation.model.ResourceReservation;
import com.patientportal.domain.reservation.model.ResourceReservationStatus;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.model.Room;
import com.patientportal.domain.resource.model.WorkingPeriod;
import com.patientportal.domain.resource.model.WorkingSchedule;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.repository.WorkingScheduleRepository;
import com.patientportal.domain.resource.service.ResourceAvailabilityService;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.infrastructure.persistence.postgres.appointment.adapter.PostgresAppointmentRepository;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.appointment.mapper.AppointmentMapper;
import com.patientportal.infrastructure.persistence.postgres.appointment.repository.AppointmentJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.adapter.PostgresPatientRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.patient.mapper.PatientMapper;
import com.patientportal.infrastructure.persistence.postgres.patient.repository.PatientJpaRepository;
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
import com.patientportal.infrastructure.persistence.postgres.staff.adapter.PostgresStaffRepository;
import com.patientportal.infrastructure.persistence.postgres.staff.entity.StaffJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.staff.mapper.StaffMapper;
import com.patientportal.infrastructure.persistence.postgres.staff.repository.StaffJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.triage.adapter.PostgresTriageAssessmentRepository;
import com.patientportal.infrastructure.persistence.postgres.triage.entity.TriageAssessmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.triage.mapper.TriageAssessmentMapper;
import com.patientportal.infrastructure.persistence.postgres.triage.repository.TriageAssessmentJpaRepository;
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
    private StaffRepository staff;
    @Autowired
    private FacilityRepository facilities;
    @Autowired
    private RoomRepository rooms;
    @Autowired
    private WorkingScheduleRepository schedules;
    @Autowired
    private SlotGenerationService generator;
    @Autowired
    private AppointmentRepository appointments;
    @Autowired
    private AppointmentJpaRepository appointmentRows;
    @Autowired
    private ResourceReservationJpaRepository reservationRows;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void discoversActiveCatalogResourcesByFacilityAndStaffType() {
        Facility main = Facility.create(UUID.randomUUID().toString(), "Main clinic");
        Facility other = Facility.create(UUID.randomUUID().toString(), "Other clinic");
        Facility inactive = Facility.create(UUID.randomUUID().toString(), "Inactive clinic").deactivate();
        facilities.save(main);
        facilities.save(other);
        facilities.save(inactive);
        Room matching = Room.create(UUID.randomUUID().toString(), "Matching room", main);
        rooms.save(matching);
        rooms.save(Room.create(UUID.randomUUID().toString(), "Inactive room", main).deactivate());
        rooms.save(Room.create(UUID.randomUUID().toString(), "Other room", other));
        Staff doctor = saveStaff(StaffType.DOCTOR);
        Staff nurse = saveStaff(StaffType.NURSE);
        Staff inactiveDoctor = saveStaff(StaffType.DOCTOR);
        inactiveDoctor.deactivate();
        staff.save(inactiveDoctor);
        Staff office = saveStaff(StaffType.OFFICE_STAFF);
        Staff admin = saveStaff(StaffType.ADMINISTRATOR);

        assertThat(facilities.findActive()).extracting(Facility::getFacilityId)
                .contains(main.getFacilityId(), other.getFacilityId()).doesNotContain(inactive.getFacilityId());
        assertThat(rooms.findActiveByFacilityId(main.getFacilityId())).extracting(Room::getRoomId)
                .containsExactly(matching.getRoomId());
        assertThat(staff.findActiveByType(StaffType.DOCTOR)).extracting(Staff::getStaffId).contains(doctor.getStaffId())
                .doesNotContain(inactiveDoctor.getStaffId(), nurse.getStaffId(), office.getStaffId(), admin.getStaffId());
        assertThat(staff.findActiveByType(StaffType.NURSE)).extracting(Staff::getStaffId).contains(nurse.getStaffId())
                .doesNotContain(doctor.getStaffId(), office.getStaffId(), admin.getStaffId());
    }

    @Test
    void generatesAProposalAroundScheduleGapsAndBookingsWithoutWriting() {
        String prefix = UUID.randomUUID().toString();
        Facility facility = Facility.create(prefix, "Slot test clinic");
        Room bookedRoom = Room.create(prefix + "-a", "Booked room", facility);
        Room freeRoom = Room.create(prefix + "-b", "Free room", facility);
        Staff bookedDoctor = saveStaff(StaffType.DOCTOR);
        Staff freeDoctor = saveStaff(StaffType.DOCTOR);
        facilities.save(facility);
        rooms.save(bookedRoom);
        rooms.save(freeRoom);
        LocalDateTime now = LocalDateTime.of(2026, 12, 7, 9, 0);
        List<WorkingPeriod> morning = List.of(
                new WorkingPeriod(now.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(11, 0)));
        List<WorkingPeriod> split = List.of(
                new WorkingPeriod(now.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(9, 30)),
                new WorkingPeriod(now.getDayOfWeek(), LocalTime.of(10, 0), LocalTime.of(11, 0)));
        schedules.save(WorkingSchedule.forFacility(facility, morning));
        schedules.save(WorkingSchedule.forRoom(bookedRoom, morning));
        schedules.save(WorkingSchedule.forRoom(freeRoom, split));
        schedules.save(WorkingSchedule.forStaff(bookedDoctor, morning));
        schedules.save(WorkingSchedule.forStaff(freeDoctor, morning));
        ResourceReservation booking = ResourceReservation.reserve(UUID.randomUUID().toString(),
                UUID.randomUUID().toString(), new TimeSlot(now, now.plusHours(2)),
                Map.of(ROOM, bookedRoom.getRoomId(), FACILITY, facility.getFacilityId(), DOCTOR, bookedDoctor.getStaffId()),
                now.minusHours(1));
        repository.save(booking);
        Appointment draft = Appointment.createDraft(UUID.randomUUID().toString(), UUID.randomUUID().toString(), now);
        appointments.save(draft);
        long reservationCount = reservationRows.count();
        long appointmentCount = appointmentRows.count();

        AppointmentPreferences preferences = new AppointmentPreferences(
                bookedDoctor.getStaffId(), facility.getFacilityId(), now.toLocalDate(), LocalTime.of(9, 0), LocalTime.of(9, 45));
        assertThat(generator.generate(VisitType.CONSULTATION, preferences, now, now.toLocalDate(), now.toLocalDate(), 1))
                .containsExactly(new AppointmentProposal(new TimeSlot(now.plusHours(1), now.plusMinutes(90)),
                        freeDoctor.getStaffId(), null, freeRoom.getRoomId(), facility.getFacilityId()));

        assertThat(reservationRows.count()).isEqualTo(reservationCount);
        assertThat(appointmentRows.count()).isEqualTo(appointmentCount);
        assertThat(appointments.findById(draft.getAppointmentId()).orElseThrow().snapshot()).isEqualTo(draft.snapshot());
        assertSameState(reload(booking), booking);
    }

    private Staff saveStaff(StaffType type) {
        String id = UUID.randomUUID().toString();
        Staff member = new Staff(id, "Synthetic staff", id + "@example.test", type);
        staff.save(member);
        return member;
    }

    @Test
    void queriesOnlyActiveReservationsForTheExactTypedId() {
        String sharedId = UUID.randomUUID().toString();
        String facilityId = UUID.randomUUID().toString();
        ResourceReservation room = reservation(Map.of(ROOM, sharedId, FACILITY, facilityId));
        ResourceReservation doctor = reservation(Map.of(DOCTOR, sharedId, ROOM, sharedId + "-other"));
        repository.save(room);
        repository.save(doctor);
        repository.save(reservation(Map.of(ROOM, sharedId)).release(RELEASED_AT));
        repository.save(reservation(Map.of(ROOM, sharedId + "-other")));

        List<ResourceReservation> matches = repository.findActiveByResource(new ResourceReference(ROOM, sharedId));

        assertThat(matches).hasSize(1);
        ResourceReservation restored = matches.getFirst();
        assertSameState(restored, room);
        TimeSlot touching = new TimeSlot(SLOT.endTime(), SLOT.endTime().plusNanos(2));
        TimeSlot overlapsByOneNanosecond = new TimeSlot(SLOT.endTime().minusNanos(1), touching.endTime());
        assertThat(touching.overlaps(restored.getTimeSlot())).isFalse();
        assertThat(overlapsByOneNanosecond.overlaps(restored.getTimeSlot())).isTrue();
        assertThat(repository.findActiveByResource(new ResourceReference(DOCTOR, sharedId)))
                .extracting(ResourceReservation::getReservationId).containsExactly(doctor.getReservationId());
        assertThat(repository.findActiveByResource(new ResourceReference(FACILITY, facilityId)))
                .extracting(ResourceReservation::getReservationId).containsExactly(room.getReservationId());
        assertThat(repository.findActiveByResource(new ResourceReference(NURSE, sharedId))).isEmpty();
    }

    @Test
    void bookedRoomDoesNotBlockAnotherRoomOrTheSharedFacilityAtTheSameTime() {
        Facility facility = Facility.create(UUID.randomUUID().toString(), "Demo clinic");
        Room roomA = Room.create(UUID.randomUUID().toString(), "Room A", facility);
        Room roomB = Room.create(UUID.randomUUID().toString(), "Room B", facility);
        facilities.save(facility);
        rooms.save(roomA);
        rooms.save(roomB);

        LocalDateTime start = LocalDateTime.of(2026, 12, 7, 10, 0);
        TimeSlot slot = new TimeSlot(start, start.plusMinutes(30));
        List<WorkingPeriod> periods = List.of(
                new WorkingPeriod(start.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(17, 0)));
        WorkingSchedule scheduleA = WorkingSchedule.forRoom(roomA, periods);
        WorkingSchedule scheduleB = WorkingSchedule.forRoom(roomB, periods);
        WorkingSchedule facilitySchedule = WorkingSchedule.forFacility(facility, periods);
        schedules.save(scheduleA);
        schedules.save(scheduleB);
        schedules.save(facilitySchedule);

        ResourceReservation booking = ResourceReservation.reserve(UUID.randomUUID().toString(),
                UUID.randomUUID().toString(), slot, Map.of(ROOM, roomA.getRoomId(), FACILITY, facility.getFacilityId()),
                start.minusHours(1));
        repository.save(booking);
        ResourceAvailabilityService service = new ResourceAvailabilityService(
                staff, facilities, rooms, schedules, repository, new ClinicSchedulingPolicy());

        assertThat(service.isAvailable(scheduleA.getResource(), slot)).isFalse();
        assertThat(service.isAvailable(scheduleB.getResource(), slot)).isTrue();
        assertThat(service.isAvailable(facilitySchedule.getResource(), slot)).isTrue();

        repository.save(reload(booking).release(start.minusMinutes(5)));
        assertThat(service.isAvailable(scheduleA.getResource(), slot)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = ResourceReservationStatus.class, names = {"RESERVED", "RELEASED"})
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
    @EnableJpaRepositories(basePackageClasses = {
            ResourceReservationJpaRepository.class, FacilityJpaRepository.class, StaffJpaRepository.class,
            AppointmentJpaRepository.class, PatientJpaRepository.class, TriageAssessmentJpaRepository.class
    })
    @Import({ResourceReservationMapper.class, PostgresResourceReservationRepository.class,
            FacilityMapper.class, RoomMapper.class, WorkingScheduleMapper.class, StaffMapper.class,
            PostgresFacilityRepository.class, PostgresRoomRepository.class, PostgresWorkingScheduleRepository.class,
            PostgresStaffRepository.class, DomainServiceConfig.class, SlotGenerationService.class,
            AppointmentMapper.class, PostgresAppointmentRepository.class, PatientMapper.class,
            PostgresPatientRepository.class, TriageAssessmentMapper.class, PostgresTriageAssessmentRepository.class,
            AppointmentSchedulingService.class})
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
            factory.setPackagesToScan(ResourceReservationJpaEntity.class.getPackageName(),
                    FacilityJpaEntity.class.getPackageName(), StaffJpaEntity.class.getPackageName(),
                    AppointmentJpaEntity.class.getPackageName(), PatientJpaEntity.class.getPackageName(),
                    TriageAssessmentJpaEntity.class.getPackageName());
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
