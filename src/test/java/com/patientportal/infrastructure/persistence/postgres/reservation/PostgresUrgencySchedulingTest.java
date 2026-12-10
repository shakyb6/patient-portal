package com.patientportal.infrastructure.persistence.postgres.reservation;

import com.patientportal.application.appointment.AppointmentSchedulingService;
import com.patientportal.application.appointment.SlotGenerationService;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentIntake;
import com.patientportal.domain.appointment.model.AppointmentPreferences;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentState;
import com.patientportal.domain.appointment.model.ClinicalContext;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.model.TriageConsent;
import com.patientportal.domain.appointment.model.ValidationResult;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.reservation.model.ResourceReservation;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.model.Room;
import com.patientportal.domain.resource.model.WorkingPeriod;
import com.patientportal.domain.resource.model.WorkingSchedule;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.repository.WorkingScheduleRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.domain.triage.model.TriageAssessment;
import com.patientportal.domain.triage.model.TriageResult;
import com.patientportal.domain.triage.model.UrgencyScore;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import com.patientportal.infrastructure.persistence.postgres.reservation.repository.ResourceReservationJpaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.patientportal.domain.appointment.model.AppointmentStatus.REFERRED_TO_CLINICAL_STAFF;
import static com.patientportal.domain.appointment.model.ResourceType.FACILITY;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringJUnitConfig(PostgresResourceReservationRepositoryTest.Config.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@EnabledIfEnvironmentVariable(named = "APPOINTMENT_TEST_JDBC_URL", matches = "jdbc:postgresql:.*")
class PostgresUrgencySchedulingTest {
    private static final LocalDateTime WEDNESDAY = LocalDateTime.of(2026, 12, 9, 9, 0);

    @Autowired
    private AppointmentSchedulingService scheduling;
    @Autowired
    private SlotGenerationService slots;
    @Autowired
    private AppointmentRepository appointments;
    @Autowired
    private TriageAssessmentRepository assessments;
    @Autowired
    private ResourceReservationRepository reservations;
    @Autowired
    private ResourceReservationJpaRepository reservationRows;
    @Autowired
    private StaffRepository staff;
    @Autowired
    private FacilityRepository facilities;
    @Autowired
    private RoomRepository rooms;
    @Autowired
    private WorkingScheduleRepository schedules;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void urgentReturnsAvailableSameDayAlternativeWithoutWriting() {
        Appointment appointment = urgentAppointment(WEDNESDAY, 61);
        Room room = seedAvailableResources(WEDNESDAY);
        AppointmentState before = appointment.snapshot();
        long beforeReservations = reservationRows.count();

        List<AppointmentProposal> candidates = find(appointment, WEDNESDAY);

        assertThat(candidates).hasSize(1);
        assertThat(candidates.getFirst().timeSlot()).isEqualTo(
                new TimeSlot(WEDNESDAY.plusHours(1), WEDNESDAY.plusMinutes(90)));
        assertThat(candidates.getFirst().roomId()).isEqualTo(room.getRoomId());
        assertThat(candidates.getFirst().facilityId()).isEqualTo(room.getFacilityId());
        assertThat(reload(appointment).snapshot()).isEqualTo(before);
        assertThat(reservationRows.count()).isEqualTo(beforeReservations);
    }

    @ParameterizedTest
    @ValueSource(strings = {"closed", "elapsed", "blocked"})
    void urgentRefersWhenSameDayIsUnavailableDespiteSlotsTomorrow(String scenario) {
        LocalDateTime now = switch (scenario) {
            case "closed" -> WEDNESDAY.minusDays(3);
            case "elapsed" -> WEDNESDAY.withHour(16).withMinute(45);
            case "blocked" -> WEDNESDAY;
            default -> throw new IllegalArgumentException(scenario);
        };
        Appointment appointment = urgentAppointment(now, 80);
        TriageAssessment original = onlyAssessment(appointment);
        Room room = seedAvailableResources(now);
        if (scenario.equals("blocked")) {
            TimeSlot day = new TimeSlot(now, now.withHour(17));
            reservations.save(ResourceReservation.reserve(newId(), newId(), day,
                    Map.of(ROOM, room.getRoomId(), FACILITY, room.getFacilityId()), now.minusHours(1)));
        }
        long reservationCount = reservationRows.count();
        var tomorrow = now.toLocalDate().plusDays(1);
        assertThat(slots.generate(VisitType.CONSULTATION, null, now, tomorrow, tomorrow, 1)).hasSize(1);

        assertThat(find(appointment, now)).isEmpty();
        Appointment referred = reload(appointment);
        assertThat(referred.getStatus()).isEqualTo(REFERRED_TO_CLINICAL_STAFF);
        assertThat(referred.getProposal()).isNull();
        assertThat(referred.getUpdatedAt()).isEqualTo(now);
        assertThat(find(appointment, now.plusMinutes(1))).isEmpty();
        assertThat(reload(appointment).snapshot()).isEqualTo(referred.snapshot());
        assertUnchangedAssessment(appointment, original);
        assertThat(reservationRows.count()).isEqualTo(reservationCount);
    }

    @Test
    void failedReferralWriteRollsBackWithoutChangingTheAssessment() {
        Appointment appointment = urgentAppointment(WEDNESDAY, 61);
        AppointmentState before = appointment.snapshot();
        TriageAssessment original = onlyAssessment(appointment);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> transaction.executeWithoutResult(ignored -> {
            entityManager.createNativeQuery("""
                    alter table {h-schema}appointments add constraint test_reject_urgent_referral
                    check (status <> 'REFERRED_TO_CLINICAL_STAFF') not valid
                    """).executeUpdate();
            find(appointment, WEDNESDAY);
        })).isInstanceOf(DataIntegrityViolationException.class).hasStackTraceContaining("test_reject_urgent_referral");

        assertThat(reload(appointment).snapshot()).isEqualTo(before);
        assertUnchangedAssessment(appointment, original);
    }

    private Appointment urgentAppointment(LocalDateTime now, int score) {
        LocalDateTime submitted = now.minusHours(1);
        Appointment appointment = Appointment.createDraft(newId(), newId(), submitted);
        appointment.updateDraft(new AppointmentIntake(VisitType.CONSULTATION, "Synthetic visit", null, null),
                new ClinicalContext(30, null, null, false, null, null),
                new AppointmentPreferences("unknown-doctor", "unknown-facility", now.toLocalDate().plusDays(1),
                        LocalTime.of(10, 0), LocalTime.of(10, 30)),
                null, new TriageConsent(true, true), submitted);
        appointment.submit("REQ-" + appointment.getAppointmentId(), submitted);
        appointment.markValidated(new ValidationResult(List.of()), submitted);
        appointment.startTriage(submitted);
        appointment.markReadyForProposal(submitted);
        appointments.save(appointment);
        assessments.save(TriageAssessment.start(newId(), appointment.getAppointmentId(), submitted.toInstant(ZoneOffset.UTC))
                .complete(new TriageResult(new UrgencyScore(score)), submitted.toInstant(ZoneOffset.UTC)));
        return appointment;
    }

    private Room seedAvailableResources(LocalDateTime now) {
        Facility facility = Facility.create(newId(), "Synthetic clinic");
        Room room = Room.create(newId(), "Synthetic room", facility);
        String doctorId = newId();
        Staff doctor = new Staff(doctorId, "Synthetic doctor", doctorId + "@example.test", StaffType.DOCTOR);
        facilities.save(facility);
        rooms.save(room);
        staff.save(doctor);
        List<WorkingPeriod> periods = List.of(
                new WorkingPeriod(now.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(17, 0)),
                new WorkingPeriod(now.plusDays(1).getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(17, 0)));
        schedules.save(WorkingSchedule.forFacility(facility, periods));
        schedules.save(WorkingSchedule.forRoom(room, periods));
        schedules.save(WorkingSchedule.forStaff(doctor, periods));
        return room;
    }

    private List<AppointmentProposal> find(Appointment appointment, LocalDateTime now) {
        var tomorrow = now.toLocalDate().plusDays(1);
        return scheduling.findCandidates(appointment.getAppointmentId(), now, tomorrow, tomorrow, 1);
    }

    private Appointment reload(Appointment appointment) {
        return appointments.findById(appointment.getAppointmentId()).orElseThrow();
    }

    private TriageAssessment onlyAssessment(Appointment appointment) {
        List<TriageAssessment> history = assessments.findByAppointmentId(appointment.getAppointmentId());
        assertThat(history).hasSize(1);
        return history.getFirst();
    }

    private void assertUnchangedAssessment(Appointment appointment, TriageAssessment original) {
        TriageAssessment stored = onlyAssessment(appointment);
        assertThat(stored.getAssessmentId()).isEqualTo(original.getAssessmentId());
        assertThat(stored.getStatus()).isEqualTo(original.getStatus());
        assertThat(stored.getResult()).isEqualTo(original.getResult());
        assertThat(stored.getAuditHistory()).isEqualTo(original.getAuditHistory());
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }
}
