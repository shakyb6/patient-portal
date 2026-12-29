package com.patientportal.infrastructure.persistence.postgres.appointment;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.parser.StrictErrorHandler;
import com.jayway.jsonpath.JsonPath;
import com.patientportal.application.appointment.BookingLocks;
import com.patientportal.application.appointment.AppointmentLifecycleService;
import com.patientportal.application.notification.AppointmentReminderService;
import com.patientportal.application.appointment.ProposalHolds;
import com.patientportal.infrastructure.scheduling.ProposalHoldExpiryJob;
import com.patientportal.application.appointment.StaffAppointmentAccess;
import com.patientportal.application.appointment.StaffAppointmentMonitoringService;
import com.patientportal.application.appointment.AppointmentRequestService;
import com.patientportal.application.appointment.AppointmentSchedulingService;
import com.patientportal.application.appointment.SlotGenerationService;
import com.patientportal.application.identity.AuthenticationService;
import com.patientportal.application.patient.PatientProfileService;
import com.patientportal.application.patient.PatientResourceCatalog;
import com.patientportal.presentation.controller.PatientResourceCatalogController;
import com.patientportal.presentation.dto.response.PatientAppointmentResponses;
import com.patientportal.application.triage.TriageEngine;
import com.patientportal.application.triage.TriageEngineUnavailableException;
import com.patientportal.domain.appointment.model.ClinicalContext;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentIntake;
import com.patientportal.domain.appointment.model.AppointmentPreferences;
import com.patientportal.domain.appointment.model.AppointmentState;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.TriageConsent;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.policy.VisitSchedulingPolicy;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserAccount;
import com.patientportal.domain.identity.model.UserRole;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import com.patientportal.domain.notification.model.Notification.Type;
import com.patientportal.domain.notification.model.ReminderSettings;
import com.patientportal.domain.notification.repository.NotificationRepository;
import com.patientportal.domain.notification.repository.ReminderSettingsRepository;
import com.patientportal.domain.patient.model.Address;
import com.patientportal.domain.patient.model.EmergencyContact;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.model.Room;
import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.model.WorkingPeriod;
import com.patientportal.domain.resource.model.WorkingSchedule;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.repository.WorkingScheduleRepository;
import com.patientportal.domain.resource.service.ResourceAvailabilityService;
import com.patientportal.domain.triage.model.TriageAssessmentStatus;
import com.patientportal.domain.triage.model.TriageReasonCode;
import com.patientportal.domain.triage.model.TriageAssessment;
import com.patientportal.domain.triage.model.TriageResult;
import com.patientportal.domain.triage.model.UrgencyScore;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import com.patientportal.domain.reservation.model.ResourceReservationStatus;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import com.patientportal.infrastructure.triage.TriageHttpStub;
import com.patientportal.infrastructure.security.BCryptPasswordHasher;
import com.patientportal.infrastructure.security.JwtAccessTokens;
import com.patientportal.infrastructure.security.PortalAuthenticationProvider;
import com.patientportal.infrastructure.security.PortalJwtAuthenticationConverter;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.patient.repository.PatientJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.adapter.PostgresPatientRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.mapper.PatientMapper;
import com.patientportal.infrastructure.scheduling.AppointmentReminderJob;
import com.patientportal.presentation.controller.PatientAppointmentController;
import com.patientportal.presentation.controller.PatientFhirController;
import com.patientportal.presentation.controller.PatientFhirMapper;
import com.patientportal.presentation.controller.StaffAppointmentController;
import com.patientportal.presentation.exception.AppointmentExceptionHandler;
import com.patientportal.presentation.exception.GlobalExceptionHandler;
import com.patientportal.presentation.security.SecurityConfig;
import jakarta.servlet.Filter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.DayOfWeek;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static com.patientportal.domain.appointment.model.ResourceType.DOCTOR;
import static com.patientportal.domain.appointment.model.ResourceType.FACILITY;
import static com.patientportal.domain.appointment.model.ResourceType.NURSE;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(PatientAppointmentApiTest.Config.class)
@TestPropertySource(properties = {"portal.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "portal.appointments.holds-enabled=false", "portal.appointments.demo-emergency-override=true"})
@EnabledIfEnvironmentVariable(named = "APPOINTMENT_TEST_JDBC_URL", matches = "jdbc:postgresql:.*")
class PatientAppointmentApiTest {
    private static final String APPOINTMENTS = "/api/patient/appointments";
    private static final String FHIR = "/api/patient/fhir";
    private static final String FHIR_JSON = "application/fhir+json";
    private static final FhirContext FHIR_R4 = FhirContext.forR4();
    private static final LocalDate BOOKING_DAY = LocalDate.now().plusDays(7)
            .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
    private static final LocalDateTime BOOKING_NOW = BOOKING_DAY.atTime(8, 0);

    @Autowired
    private WebApplicationContext context;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilter;
    @Autowired
    private JwtAccessTokens tokens;
    @Autowired
    private UserAccountRepository accounts;
    @Autowired
    private PatientRepository patients;
    @Autowired
    private PatientJpaRepository patientRows;
    @Autowired
    private NotificationRepository notifications;
    @Autowired
    private ReminderSettingsRepository reminderSettings;
    @Autowired
    private AppointmentReminderJob reminderJob;
    @MockitoSpyBean
    private ProposalHolds holds;
    @Autowired
    private ProposalHoldExpiryJob holdExpiryJob;
    @Autowired
    private StaffRepository staff;
    @MockitoSpyBean
    private AppointmentRepository appointments;
    @Autowired
    private SlotGenerationService slots;
    @Autowired
    private AppointmentSchedulingService scheduling;
    @Autowired
    private FacilityRepository facilities;
    @Autowired
    private RoomRepository rooms;
    @Autowired
    private WorkingScheduleRepository schedules;
    @Autowired
    private ResourceReservationRepository reservations;
    @Autowired
    private ResourceAvailabilityService resourceAvailability;
    @MockitoBean
    private Clock clinicClock;
    @MockitoSpyBean
    private BookingLocks bookingLocks;
    @MockitoSpyBean
    private TriageAssessmentRepository assessments;
    @MockitoSpyBean
    private TriageEngine engine;
    @MockitoSpyBean
    private AppointmentRequestService service;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @PersistenceContext
    private EntityManager entityManager;

    private MockMvc mvc;
    private final AtomicReference<Instant> bookingTime = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        reset(slots);
        bookingTime.set(BOOKING_NOW.toInstant(ZoneOffset.UTC));
        when(clinicClock.getZone()).thenReturn(ZoneOffset.UTC);
        when(clinicClock.instant()).thenAnswer(call -> bookingTime.get());
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
    }

    @Test
    void fhirProfileUsesTheAuthenticatedHolderAndOmitsPrivateData() throws Exception {
        String patientId = "historical_" + UUID.randomUUID();
        String owner = patientToken(patientId);
        String otherPatientId = UUID.randomUUID().toString();
        String other = patientToken(otherPatientId);
        var postgres = new PostgresPatientRepository(patientRows, new PatientMapper());
        postgres.save(new Patient(patientId, "Synthetic Patient Example", "synthetic@example.test", null,
                new Address("1 Example Road", null, "Test City", "Test State", "12345", "Test Country"),
                new EmergencyContact("Unexported Contact", "Other", "0123456789")));
        when(patients.findById(patientId)).thenAnswer(call -> postgres.findById(patientId));

        var parser = FHIR_R4.newJsonParser().setParserErrorHandler(new StrictErrorHandler());
        String json = fhirJson("/profile", owner);
        var profile = parser.parseResource(org.hl7.fhir.r4.model.Patient.class, json);
        assertThat(profile.hasId()).isFalse();
        assertThat(profile.getIdentifierFirstRep().getSystem()).isEqualTo("urn:patient-portal:patient-id");
        assertThat(profile.getIdentifierFirstRep().getValue()).isEqualTo(patientId);
        assertThat(profile.getNameFirstRep().getText()).isEqualTo("Synthetic Patient Example");
        assertThat(profile.getTelecom()).hasSize(1);
        assertThat(profile.getTelecomFirstRep().getValue()).isEqualTo("synthetic@example.test");
        assertThat(profile.getAddressFirstRep().getLine()).hasSize(1);
        assertThat(json).doesNotContain("Unexported Contact", "passwordHash", "roles", "birthDate", "gender");

        String otherJson = fhirJson("/profile", other);
        var otherProfile = parser.parseResource(org.hl7.fhir.r4.model.Patient.class, otherJson);
        assertThat(otherJson).doesNotContain(patientId, "Synthetic Patient Example");
        assertThat(otherProfile.getIdElement().getIdPart()).isEqualTo(otherPatientId);
        assertThat(otherProfile.getTelecom()).hasSize(2);
        assertThat(otherProfile.hasAddress()).isFalse();

        for (String path : List.of("/profile", "/appointments", "/appointments/unknown")) {
            mvc.perform(get(FHIR + path)).andExpect(status().isUnauthorized());
            mvc.perform(bearer(get(FHIR + path), "invalid")).andExpect(status().isUnauthorized());
            mvc.perform(bearer(get(FHIR + path), staffToken(UserRole.OFFICE_STAFF))).andExpect(status().isForbidden());
            mvc.perform(bearer(get(FHIR + path), staffToken(UserRole.ADMIN))).andExpect(status().isForbidden());
            mvc.perform(bearer(post(FHIR + path), owner)).andExpect(status().isMethodNotAllowed());
        }
    }

    @Test
    void fhirAppointmentsExportOnlyOwnedCurrentConfirmedBookings() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        String otherPatient = UUID.randomUUID().toString();
        String other = patientToken(otherPatient);
        var resources = bookingResources();
        var future = confirm(offered(patient, VisitType.CONSULTATION, resources, bookingSlot(12, 30)), owner);
        var past = confirm(offered(patient, VisitType.CONSULTATION, resources, bookingSlot(9, 30)), owner);
        var completed = confirm(offered(patient, VisitType.CONSULTATION, resources, bookingSlot(10, 30)), owner);
        var noShow = confirm(offered(patient, VisitType.CONSULTATION, resources, bookingSlot(11, 30)), owner);
        var cancelled = confirm(offered(patient, VisitType.CONSULTATION, resources, lifecycleSlot(11, 30)), owner);
        mvc.perform(cancelAction(cancelled, owner)).andExpect(status().isOk());
        var original = confirm(offered(patient, VisitType.CONSULTATION, resources, lifecycleSlot(13, 30)), owner);
        var replacement = offered(patient, VisitType.CONSULTATION, resources, lifecycleSlot(14, 30));
        mvc.perform(rescheduleAction(original, replacement, owner)).andExpect(status().isOk());
        var pending = offered(patient, VisitType.CONSULTATION, resources, bookingSlot(14, 30));
        var foreign = confirm(offered(otherPatient, VisitType.CONSULTATION, resources, bookingSlot(13, 30)), other);
        String draft = appointmentId(createDraft(owner));
        setBookingTime(BOOKING_DAY.atTime(11, 45));
        String office = staffToken(UserRole.OFFICE_STAFF);
        mvc.perform(attendanceAction(completed, "complete", office)).andExpect(status().isOk());
        mvc.perform(attendanceAction(noShow, "no-show", office)).andExpect(status().isOk());
        ZoneId clinicZone = ZoneId.of("Asia/Kolkata");
        when(clinicClock.getZone()).thenReturn(clinicZone);
        bookingTime.set(BOOKING_DAY.atTime(11, 45).atZone(clinicZone).toInstant());
        var parser = FHIR_R4.newJsonParser().setParserErrorHandler(new StrictErrorHandler());

        String json = fhirJson("/appointments", owner);
        var bundle = parser.parseResource(org.hl7.fhir.r4.model.Bundle.class, json);
        assertThat(bundle.getType()).isEqualTo(org.hl7.fhir.r4.model.Bundle.BundleType.COLLECTION);
        assertThat(bundle.getEntry()).extracting(entry -> entry.getFullUrl()).containsExactly(
                "urn:uuid:" + past.getAppointmentId(), "urn:uuid:" + future.getAppointmentId(),
                "urn:uuid:" + replacement.getAppointmentId());
        assertThat(json).doesNotContain("Synthetic visit", "clinicalContext", "urgencyScore", "holdExpiresAt", otherPatient);
        var empty = parser.parseResource(org.hl7.fhir.r4.model.Bundle.class, fhirJson("/appointments", patientToken()));
        assertThat(empty.getEntry()).isEmpty();

        var exported = parser.parseResource(org.hl7.fhir.r4.model.Appointment.class,
                fhirJson("/appointments/" + future.getAppointmentId(), owner));
        assertThat(exported.getIdElement().getIdPart()).isEqualTo(future.getAppointmentId());
        assertThat(exported.getStatus().toCode()).isEqualTo("booked");
        assertThat(exported.getIdentifierFirstRep().getSystem()).isEqualTo("urn:patient-portal:booking-number");
        assertThat(exported.getIdentifierFirstRep().getValue()).isEqualTo(future.getAppointmentNumber());
        assertThat(exported.getStart().toInstant()).isEqualTo(BOOKING_DAY.atTime(12, 0).atZone(clinicZone).toInstant());
        assertThat(exported.getEnd().toInstant()).isEqualTo(BOOKING_DAY.atTime(12, 30).atZone(clinicZone).toInstant());
        assertThat(exported.getServiceTypeFirstRep().getText()).isEqualTo("CONSULTATION");
        var participant = exported.getParticipantFirstRep();
        assertThat(participant.getStatus().toCode()).isEqualTo("accepted");
        assertThat(participant.getActor().getType()).isEqualTo("Patient");
        assertThat(participant.getActor().getIdentifier().getSystem()).isEqualTo("urn:patient-portal:patient-id");
        assertThat(participant.getActor().getIdentifier().getValue()).isEqualTo(patient);

        for (String id : List.of(draft, pending.getAppointmentId(), cancelled.getAppointmentId(),
                completed.getAppointmentId(), noShow.getAppointmentId(), original.getAppointmentId(),
                foreign.getAppointmentId(), UUID.randomUUID().toString())) {
            var response = mvc.perform(bearer(get(FHIR + "/appointments/" + id), owner).accept(FHIR_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                    .andReturn().getResponse();
            assertThat(response.getContentAsString()).isEmpty();
        }
    }

    private String fhirJson(String path, String token) throws Exception {
        return mvc.perform(bearer(get(FHIR + path), token).accept(FHIR_JSON))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, FHIR_JSON))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn().getResponse().getContentAsString();
    }

    @ParameterizedTest
    @CsvSource({"CONSULTATION,true,outage", "CONSULTATION,false,low",
            "FOLLOW_UP,null,missing", "LAB,null,low"})
    void safetyReferralSurvivesValidationAndIgnoresConsentAndEngine(
            VisitType visit, String consent, String engineResponse) throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        if (engineResponse.equals("outage")) {
            doThrow(new TriageEngineUnavailableException("Synthetic outage")).when(engine).score(any());
        } else {
            doReturn(engineResponse.equals("low") ? 1 : null).when(engine).score(any());
        }
        String intake = """
                {"intake":{"visitType":"%s","reasonForVisit":"Possible chest pain"},
                 "clinicalContext":{"age":35,"takingMedication":false,"allergies":[" "]},
                 "preferences":{"preferredDate":"%s"},
                 "triageConsent":{"automatedTriageAccepted":%s,"informationConfirmed":false}}
                """.formatted(visit, LocalDate.now().plusDays(100), consent);
        mvc.perform(draftUpdate(path, owner, intake)).andExpect(status().isOk());
        mvc.perform(bearer(post(path + "/submit"), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFERRED_TO_CLINICAL_STAFF"))
                .andExpect(jsonPath("$.emergencyGuidance.message").isNotEmpty())
                .andExpect(jsonPath("$.proposal").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("preferredDate")))
                .andExpect(jsonPath("$.validationErrors[*].field").value(hasItem("allergies")))
                .andExpect(jsonPath("$.safetyReferral").doesNotHaveJsonPath())
                .andExpect(jsonPath("$..urgencyScore").isEmpty());
        verifyNoInteractions(engine, assessments, slots);
        var saved = appointments.findById(appointmentId(path)).orElseThrow();
        assertThat(saved.getSafetyReferral().criterionId()).isEqualTo("CHEST_PAIN");
        assertThat(saved.getSafetyReferral().guidancePresentedAt()).isNull();
        assertThat(saved.getReservationId()).isNull();
        assertThat(assessments.findByAppointmentId(saved.getAppointmentId())).isEmpty();
        mvc.perform(bearer(get(path), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.emergencyGuidance.message").isNotEmpty());
    }

    @Test
    void safetyAuditAndReceiptPersistAndBookingCannotResumeWithLowAssessment() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        String office = staffToken(UserRole.OFFICE_STAFF);
        String path = createDraft(owner);
        String id = appointmentId(path);
        String receipt = path + "/emergency-guidance/presented";
        String staffPath = "/api/staff/appointments/" + id;
        mvc.perform(bearer(post(receipt), owner)).andExpect(status().isConflict());
        mvc.perform(draftUpdate(path, owner, validDraft().replace("Synthetic visit", "No chest pain, but trouble breathing.")))
                .andExpect(status().isOk());
        var draft = appointments.findById(id).orElseThrow();
        Instant previous = Instant.now().minusSeconds(10);
        assessments.save(TriageAssessment.start(UUID.randomUUID().toString(), id, previous)
                .complete(new TriageResult(new UrgencyScore(0)), previous));

        try (var executor = Executors.newFixedThreadPool(3)) {
            var first = executor.submit(() -> mvc.perform(bearer(post(path + "/submit"), owner))
                    .andExpect(status().isOk()).andReturn());
            var second = executor.submit(() -> mvc.perform(bearer(post(path + "/submit"), owner))
                    .andExpect(status().isOk()).andReturn());
            var alternative = executor.submit(() -> mvc.perform(proposalAction(draft, "alternative", owner))
                    .andExpect(status().isConflict()).andReturn());
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
            alternative.get(10, TimeUnit.SECONDS);
        }
        var referred = appointments.findById(id).orElseThrow();
        assertThat(referred.getSafetyReferral().criterionId()).isEqualTo("BREATHING_DIFFICULTY");
        mvc.perform(get(staffPath)).andExpect(status().isUnauthorized());
        mvc.perform(bearer(get(staffPath), owner)).andExpect(status().isForbidden());
        mvc.perform(bearer(get(staffPath), office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.safetyReferral.reasonCode").value("EMERGENCY_WARNING_SIGN"))
                .andExpect(jsonPath("$.safetyReferral.criterionVersion").value("demo-v1"))
                .andExpect(jsonPath("$.safetyReferral.decidedAt").isNotEmpty())
                .andExpect(jsonPath("$.safetyReferral.referredAt").isNotEmpty());
        mvc.perform(post(receipt)).andExpect(status().isUnauthorized());
        expectNotFound(bearer(post(receipt), patientToken()));
        mvc.perform(bearer(post(receipt), office)).andExpect(status().isForbidden());
        mvc.perform(bearer(post(receipt), owner)).andExpect(status().isNoContent());
        var presentedAt = appointments.findById(id).orElseThrow().getSafetyReferral().guidancePresentedAt();
        assertThat(presentedAt).isNotNull();
        mvc.perform(bearer(post(receipt), owner)).andExpect(status().isNoContent());
        assertThat(appointments.findById(id).orElseThrow().getSafetyReferral().guidancePresentedAt())
                .isEqualTo(presentedAt);
        mvc.perform(bearer(get(staffPath), office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.safetyReferral.guidancePresentedAt").isNotEmpty());
        mvc.perform(retryTriage(referred, office)).andExpect(status().isConflict());
        mvc.perform(proposalAction(referred, "alternative", owner)).andExpect(status().isConflict());
        mvc.perform(proposalAction(draft, "accept", owner)).andExpect(status().isConflict());
        assertThat(scheduling.findCandidates(id, BOOKING_NOW, BOOKING_DAY, BOOKING_DAY, 1)).isEmpty();
        verifyNoInteractions(engine, slots);

        var original = confirm(offered(patient, VisitType.CONSULTATION, bookingResources(), lifecycleSlot(10, 30)), owner);
        setBookingTime(BOOKING_NOW.plusSeconds(1));
        mvc.perform(rescheduleAction(original, referred, owner)).andExpect(status().isConflict());
        assertStillBooked(original);
        assertThat(appointments.findById(id).orElseThrow().getReservationId()).isNull();
    }

    @Test
    void createsReadsAndReplacesAnIncompleteDraft() throws Exception {
        String token = patientToken();
        String path = createDraft(token);
        mvc.perform(bearer(get(path), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intake").value(nullValue()));

        mvc.perform(draftUpdate(path, token, """
                {"intake":{"reasonForVisit":"Synthetic visit"},
                 "clinicalContext":{"chronicConditions":[],"allergies":["b","a","b"]},
                 "resourceRequirements":{"requiredResources":[]}}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));
        mvc.perform(bearer(get(path), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intake.reasonForVisit").value("Synthetic visit"))
                .andExpect(jsonPath("$.intake.visitType").value(nullValue()))
                .andExpect(jsonPath("$.clinicalContext.chronicConditions").value(empty()))
                .andExpect(jsonPath("$.clinicalContext.currentMedications").value(nullValue()))
                .andExpect(jsonPath("$.clinicalContext.allergies").value(contains("b", "a", "b")))
                .andExpect(jsonPath("$.resourceRequirements.requiredResources").value(empty()));

        mvc.perform(draftUpdate(path, token, "{}")).andExpect(status().isOk());
        mvc.perform(bearer(get(path), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intake").value(nullValue()))
                .andExpect(jsonPath("$.clinicalContext").value(nullValue()))
                .andExpect(jsonPath("$.resourceRequirements").value(nullValue()));
    }

    @Test
    void persistsInvalidSubmissionAndLetsTheOwnerCorrectAndResubmit() throws Exception {
        String token = patientToken();
        String path = createDraft(token);
        MvcResult invalid = mvc.perform(bearer(post(path + "/submit"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVALID"))
                .andExpect(jsonPath("$.validationErrors[*].field", hasItem("intake")))
                .andExpect(jsonPath("$.validationErrors[0].message").isNotEmpty())
                .andReturn();
        String reference = JsonPath.read(invalid.getResponse().getContentAsString(), "$.requestReference");
        verifyNoInteractions(engine, assessments, slots);

        mvc.perform(bearer(get(path), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVALID"))
                .andExpect(jsonPath("$.requestReference").value(reference))
                .andExpect(jsonPath("$.validationErrors[*].field", hasItem("intake")));

        mvc.perform(bearer(post(path + "/reopen"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.requestReference").value(reference))
                .andExpect(jsonPath("$.validationErrors").value(empty()));
        mvc.perform(draftUpdate(path, token, validDraft())).andExpect(status().isOk());
        mvc.perform(bearer(post(path + "/submit"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PROPOSAL"))
                .andExpect(jsonPath("$.requestReference").value(reference))
                .andExpect(jsonPath("$.submittedAt").isNotEmpty())
                .andExpect(jsonPath("$.validationErrors").value(empty()));
        mvc.perform(bearer(get(path), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PROPOSAL"))
                .andExpect(jsonPath("$.requestReference").value(reference));
    }

    @ParameterizedTest
    @EnumSource(value = VisitType.class, names = {"CONSULTATION", "FOLLOW_UP", "LAB"})
    void savesIncompleteClinicalDraftAndRejectsBlankSubmissionBeforeTriage(VisitType visit) throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        String incomplete = """
                {"clinicalContext":{"chronicConditions":[""],"currentMedications":null,"allergies":[]}}
                """;
        mvc.perform(draftUpdate(path, owner, incomplete)).andExpect(status().isOk());
        mvc.perform(bearer(get(path), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.clinicalContext.age").value(nullValue()))
                .andExpect(jsonPath("$.clinicalContext.chronicConditions").value(contains("")))
                .andExpect(jsonPath("$.clinicalContext.currentMedications").value(nullValue()))
                .andExpect(jsonPath("$.clinicalContext.allergies").value(empty()));

        String draft = validDraft().replace("\"CONSULTATION\"", "\"" + visit + "\"");
        String invalid = draft.replace("Synthetic visit", "\u00a0")
                .replace("\"age\":30,\"takingMedication\":false", """
                        "age":30,"takingMedication":true,
                        "chronicConditions":[""],"currentMedications":[" "],"allergies":["\u0085"]
                        """);
        mvc.perform(draftUpdate(path, owner, invalid)).andExpect(status().isOk());
        mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVALID"))
                .andExpect(jsonPath("$.proposal").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.validationErrors[*].field",
                        contains("reasonForVisit", "currentMedications", "chronicConditions", "allergies")));
        String id = appointmentId(path);
        var invalidRequest = appointments.findById(id).orElseThrow();
        assertThat(invalidRequest.getValidationErrors()).hasSize(4);
        assertThat(invalidRequest.getReservationId()).isNull();
        verifyNoInteractions(engine, assessments, slots);
        assertThat(assessments.findByAppointmentId(id)).isEmpty();

        mvc.perform(bearer(post(path + "/reopen"), owner)).andExpect(status().isOk());
        String valid = draft.replace("\"age\":30,\"takingMedication\":false", """
                "age":30,"takingMedication":true,
                "chronicConditions":[],"currentMedications":["vitamin D"],"allergies":null
                """);
        mvc.perform(draftUpdate(path, owner, valid)).andExpect(status().isOk());
        mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PROPOSAL"))
                .andExpect(jsonPath("$.validationErrors").value(empty()));
        if (visit.usesMlTriage()) {
            verify(engine).score(new TriageEngine.Input(visit, "Synthetic visit", null, null, 30,
                    null, List.of(), true, List.of("vitamin D"), null));
        } else {
            verifyNoInteractions(engine);
        }
    }

    @Test
    void requiresAValidPatientToken() throws Exception {
        mvc.perform(post(APPOINTMENTS)).andExpect(status().isUnauthorized());
        mvc.perform(bearer(post(APPOINTMENTS), "invalid")).andExpect(status().isUnauthorized());
        String id = UUID.randomUUID().toString();
        Staff member = new Staff(id, "Synthetic staff", "staff@example.test", StaffType.OFFICE_STAFF);
        when(staff.findById(id)).thenReturn(Optional.of(member));
        String staffToken = tokenFor(id, AccountHolderType.STAFF, UserRole.OFFICE_STAFF);
        mvc.perform(bearer(post(APPOINTMENTS), staffToken)).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @CsvSource({
            "CONSULTATION, null, VALIDATED",
            "FOLLOW_UP, false, REFERRED_TO_CLINICAL_STAFF",
            "LAB, false, AWAITING_PROPOSAL"
    })
    void submitAndReadReportTheConsentOutcome(String type, String consent, String expectedStatus) throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        String draft = validDraft()
                .replace("\"CONSULTATION\"", "\"" + type + "\"")
                .replace("\"automatedTriageAccepted\":true", "\"automatedTriageAccepted\":" + consent);

        mvc.perform(draftUpdate(path, owner, draft)).andExpect(status().isOk());
        mvc.perform(bearer(post(path + "/submit"), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.validationErrors").value(empty()));
        mvc.perform(bearer(get(path), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.proposal").doesNotHaveJsonPath())
                .andExpect(jsonPath("$..urgencyScore").isEmpty())
                .andExpect(jsonPath("$..urgencyBand").isEmpty())
                .andExpect(jsonPath("$..auditHistory").isEmpty());
        if ("CONSULTATION".equals(type)) {
            var awaitingConsent = appointments.findById(appointmentId(path)).orElseThrow();
            mvc.perform(proposalAction(awaitingConsent, "alternative", owner)).andExpect(status().isConflict());
        }
        verifyNoInteractions(engine, assessments);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void plannedServiceCanFindAProposalAfterAnEmptySearchOrFromHistoricalValidatedState(boolean historical)
            throws Exception {
        doReturn(true).when(holds).enabled();
        var resources = bookingResources();
        var candidate = new AppointmentProposal(bookingSlot(10, 15), null, resources.nurseId(),
                resources.roomId(), resources.facilityId());
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        Appointment waiting;
        if (historical) {
            waiting = monitoredAppointment(patient, VisitType.LAB, AppointmentStatus.VALIDATED,
                    BOOKING_NOW.minusHours(1), new TriageConsent(null, true));
        } else {
            String path = createDraft(owner);
            mvc.perform(draftUpdate(path, owner, validDraft().replace("\"CONSULTATION\"", "\"LAB\"")))
                    .andExpect(status().isOk());
            mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("AWAITING_PROPOSAL"));
            waiting = appointments.findById(appointmentId(path)).orElseThrow();
            assertThat(waiting.getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        }
        assertThat(waiting.getProposal()).isNull();
        assertThat(reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId()))).isEmpty();

        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1))).thenReturn(List.of(candidate));
        mvc.perform(proposalAction(waiting, "alternative", owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PATIENT_RESPONSE"));

        var proposal = stored(waiting).getProposal();
        assertThat(proposal.timeSlot()).isEqualTo(candidate.timeSlot());
        assertThat(reservations.findById(proposal.holdId()).orElseThrow().getStatus())
                .isEqualTo(ResourceReservationStatus.HELD);
        verifyNoInteractions(engine, assessments);
    }

    @Test
    void unansweredHoldBlocksUntilExactExpiryAndConflictCommitsTheReset() throws Exception {
        doReturn(true).when(holds).enabled();
        var resources = bookingResources();
        var candidate = new AppointmentProposal(bookingSlot(10, 15), null, resources.nurseId(),
                resources.roomId(), resources.facilityId());
        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1))).thenReturn(List.of(candidate));
        String owner = patientToken();
        var offered = submitHeldLab(owner);
        var proposal = offered.getProposal();
        var room = new ResourceReference(ROOM, resources.roomId());
        var held = reservations.findById(proposal.holdId()).orElseThrow();
        assertThat(held.getStatus()).isEqualTo(ResourceReservationStatus.HELD);
        assertThat(held.getExpiresAt()).isEqualTo(BOOKING_NOW.plusMinutes(30).toInstant(ZoneOffset.UTC));
        assertThat(resourceAvailability.isAvailable(room, candidate.timeSlot())).isFalse();
        expectNotFound(proposalAction(offered, "accept", patientToken()));

        setBookingTime(BOOKING_NOW.plusMinutes(30));
        assertThat(resourceAvailability.isAvailable(room, candidate.timeSlot())).isTrue();
        mvc.perform(proposalAction(offered, "accept", owner)).andExpect(status().isConflict());
        holds.expireCandidate(held);
        assertThat(stored(offered).getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        assertThat(stored(offered).getProposal()).isNull();
        assertThat(reservations.findById(held.getReservationId()).orElseThrow().getStatus())
                .isEqualTo(ResourceReservationStatus.EXPIRED);

        var replacement = submitHeldLab(patientToken());
        assertThat(replacement.getProposal().timeSlot()).isEqualTo(candidate.timeSlot());
    }

    @Test
    void acceptancePromotesInPlaceAndRejectionReleasesHeldResources() throws Exception {
        doReturn(true).when(holds).enabled();
        var resources = bookingResources();
        var candidate = new AppointmentProposal(bookingSlot(10, 15), null, resources.nurseId(),
                resources.roomId(), resources.facilityId());
        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1))).thenReturn(List.of(candidate));
        String firstOwner = patientToken();
        var first = submitHeldLab(firstOwner);
        mvc.perform(proposalAction(first, "reject", firstOwner)).andExpect(status().isOk());
        assertThat(reservations.findById(first.getProposal().holdId()).orElseThrow().getStatus())
                .isEqualTo(ResourceReservationStatus.RELEASED);

        String secondOwner = patientToken();
        var second = submitHeldLab(secondOwner);
        var booked = confirm(second, secondOwner);
        assertThat(booked.getReservationId()).isEqualTo(second.getProposal().holdId());
        var reservation = reservations.findById(booked.getReservationId()).orElseThrow();
        assertThat(reservation.getStatus()).isEqualTo(ResourceReservationStatus.RESERVED);
        assertThat(reservation.blocks(reservation.getExpiresAt())).isTrue();
    }

    @Test
    void expiredReplacementPreservesOriginalBookingAndCommitsExpiry() throws Exception {
        doReturn(true).when(holds).enabled();
        var resources = bookingResources();
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var original = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(10, 15)), owner);
        var candidate = new AppointmentProposal(lifecycleSlot(11, 15), null, resources.nurseId(),
                resources.roomId(), resources.facilityId());
        when(slots.generateAvoidingPatientSlots(eq(VisitType.LAB), any(), any(), any(), any(), eq(1),
                isNull(), eq(List.of(original.getProposal().timeSlot())), eq(false))).thenReturn(List.of(candidate));
        var replacement = submitHeldLab(owner);
        setBookingTime(BOOKING_NOW.plusMinutes(30));
        mvc.perform(rescheduleAction(original, replacement, owner)).andExpect(status().isConflict());
        assertStillBooked(original);
        assertThat(stored(replacement).getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        assertThat(reservations.findById(replacement.getProposal().holdId()).orElseThrow().getStatus())
                .isEqualTo(ResourceReservationStatus.EXPIRED);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void heldReplacementRescheduleRacesCancellationOrExpiryCleanup(boolean cleanup) throws Exception {
        doReturn(true).when(holds).enabled();
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var originalResources = bookingResources();
        var replacementResources = bookingResources();
        var original = confirm(offered(patient, VisitType.LAB, originalResources, lifecycleSlot(10, 15)), owner);
        var candidate = new AppointmentProposal(lifecycleSlot(11, 15), null, replacementResources.nurseId(),
                replacementResources.roomId(), replacementResources.facilityId());
        when(slots.generateAvoidingPatientSlots(eq(VisitType.LAB), any(), any(), any(), any(), eq(1),
                isNull(), eq(List.of(original.getProposal().timeSlot())), eq(false))).thenReturn(List.of(candidate));
        var replacement = submitHeldLab(owner);
        var holdId = replacement.getProposal().holdId();
        var held = reservations.findById(holdId).orElseThrow();
        var now = cleanup ? BOOKING_NOW.plusMinutes(30) : BOOKING_NOW.plusSeconds(1);
        setBookingTime(now);

        var beforeLocks = new CyclicBarrier(2);
        doAnswer(invocation -> {
            beforeLocks.await(10, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        }).when(AopTestUtils.<BookingLocks>getUltimateTargetObject(bookingLocks)).acquire(eq(patient), any());

        int rescheduleStatus;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var rescheduling = executor.submit(() -> mvc.perform(rescheduleAction(original, replacement, owner))
                    .andReturn().getResponse().getStatus());
            var competing = executor.submit(() -> {
                if (cleanup) {
                    holds.expireCandidate(held);
                    return 200;
                }
                return mvc.perform(cancelAction(original, owner)).andReturn().getResponse().getStatus();
            });
            rescheduleStatus = rescheduling.get(20, TimeUnit.SECONDS);
            assertThat(List.of(rescheduleStatus, competing.get(20, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 409);
        }

        var latestReplacement = stored(replacement);
        var latestHold = reservations.findById(holdId).orElseThrow();
        if (cleanup) {
            assertThat(rescheduleStatus).isEqualTo(409);
            assertStillBooked(original);
            assertThat(latestReplacement.getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
            assertThat(latestReplacement.getProposal()).isNull();
            assertThat(latestHold.getStatus()).isEqualTo(ResourceReservationStatus.EXPIRED);
        } else if (rescheduleStatus == 200) {
            assertThat(stored(original).getStatus()).isEqualTo(AppointmentStatus.RESCHEDULED);
            assertReleased(original, now);
            assertStillBooked(latestReplacement);
            assertThat(latestReplacement.getReservationId()).isEqualTo(holdId);
            assertThat(latestHold.getStatus()).isEqualTo(ResourceReservationStatus.RESERVED);
        } else {
            assertThat(rescheduleStatus).isEqualTo(409);
            assertThat(stored(original).getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
            assertReleased(original, now);
            assertThat(latestReplacement.snapshot()).isEqualTo(replacement.snapshot());
            assertThat(latestHold.getStatus()).isEqualTo(ResourceReservationStatus.HELD);
        }
    }

    @Test
    void expiryJobReleasesAnUnansweredHoldAtTheSlotStartCap() throws Exception {
        doReturn(true).when(holds).enabled();
        setBookingTime(BOOKING_NOW.withHour(9).withMinute(45));
        var resources = bookingResources();
        var candidate = new AppointmentProposal(bookingSlot(10, 15), null, resources.nurseId(),
                resources.roomId(), resources.facilityId());
        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1))).thenReturn(List.of(candidate));
        var offered = submitHeldLab(patientToken());
        var deadline = candidate.timeSlot().startTime().toInstant(ZoneOffset.UTC);
        assertThat(offered.getProposal().holdExpiresAt()).isEqualTo(deadline);
        var held = reservations.findById(offered.getProposal().holdId()).orElseThrow();
        assertThat(reservations.findExpiredHolds(deadline.minusNanos(1000), 100))
                .noneMatch(row -> row.getReservationId().equals(held.getReservationId()));
        setBookingTime(candidate.timeSlot().startTime());
        assertThat(reservations.findExpiredHolds(deadline, 100))
                .anyMatch(row -> row.getReservationId().equals(held.getReservationId()));
        holdExpiryJob.expireHolds();
        holdExpiryJob.expireHolds();
        assertThat(stored(offered).getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        assertThat(reservations.findById(held.getReservationId()).orElseThrow().getStatus())
                .isEqualTo(ResourceReservationStatus.EXPIRED);
    }

    private Appointment submitHeldLab(String owner) throws Exception {
        String path = createDraft(owner);
        mvc.perform(draftUpdate(path, owner, validDraft().replace("\"CONSULTATION\"", "\"LAB\"")))
                .andExpect(status().isOk());
        mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PATIENT_RESPONSE"));
        return appointments.findById(appointmentId(path)).orElseThrow();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void acceptRacingWithRejectionOrExpiryLeavesOneReservationOutcome(boolean expiry) throws Exception {
        doReturn(true).when(holds).enabled();
        var resources = bookingResources();
        var candidate = new AppointmentProposal(bookingSlot(10, 15), null, resources.nurseId(),
                resources.roomId(), resources.facilityId());
        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1))).thenReturn(List.of(candidate));
        String owner = patientToken();
        var offered = submitHeldLab(owner);
        var held = reservations.findById(offered.getProposal().holdId()).orElseThrow();
        if (expiry) {
            setBookingTime(BOOKING_NOW.plusMinutes(30));
        }
        var ready = new CountDownLatch(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var accept = executor.submit(() -> {
                ready.countDown();
                assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
                return mvc.perform(proposalAction(offered, "accept", owner)).andReturn().getResponse().getStatus();
            });
            var other = executor.submit(() -> {
                ready.countDown();
                assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
                if (expiry) {
                    holds.expireCandidate(held);
                    return 200;
                }
                return mvc.perform(proposalAction(offered, "reject", owner)).andReturn().getResponse().getStatus();
            });
            assertThat(List.of(accept.get(20, TimeUnit.SECONDS), other.get(20, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 409);
        }
        var saved = stored(offered);
        var reservation = reservations.findById(held.getReservationId()).orElseThrow();
        if (expiry) {
            assertThat(saved.getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
            assertThat(reservation.getStatus()).isEqualTo(ResourceReservationStatus.EXPIRED);
        } else if (saved.getStatus() == AppointmentStatus.CONFIRMED) {
            assertThat(saved.getReservationId()).isEqualTo(held.getReservationId());
            assertThat(reservation.getStatus()).isEqualTo(ResourceReservationStatus.RESERVED);
        } else {
            assertThat(saved.getStatus()).isEqualTo(AppointmentStatus.PROPOSAL_REJECTED);
            assertThat(reservation.getStatus()).isEqualTo(ResourceReservationStatus.RELEASED);
        }
    }

    @Test
    void rollingBackAcceptanceRestoresHoldAppointmentAndAlertTogether() throws Exception {
        doReturn(true).when(holds).enabled();
        var resources = bookingResources();
        var candidate = new AppointmentProposal(bookingSlot(10, 15), null, resources.nurseId(),
                resources.roomId(), resources.facilityId());
        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1))).thenReturn(List.of(candidate));
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var offered = submitHeldLab(owner);
        new TransactionTemplate(transactionManager).executeWithoutResult(transaction -> {
            try {
                mvc.perform(proposalAction(offered, "accept", owner)).andExpect(status().isOk());
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
            transaction.setRollbackOnly();
        });
        assertThat(stored(offered).snapshot()).isEqualTo(offered.snapshot());
        assertThat(reservations.findById(offered.getProposal().holdId()).orElseThrow().getStatus())
                .isEqualTo(ResourceReservationStatus.HELD);
        assertThat(notifications.findByPatientId(patient, 0, 10).items()).isEmpty();
    }

    @Test
    void competingSubmissionsRetryWithOneScoreAndOneAssessmentPerRequest() throws Exception {
        doReturn(true).when(holds).enabled();
        var resources = bookingResources();
        var candidate = new AppointmentProposal(bookingSlot(10, 30), resources.doctorId(), null,
                resources.roomId(), resources.facilityId());
        var firstSearches = new CountDownLatch(2);
        when(slots.generateEarliest(eq(VisitType.CONSULTATION), any(), any(), any(), any(), eq(1)))
                .thenAnswer(call -> {
                    firstSearches.countDown();
                    assertThat(firstSearches.await(10, TimeUnit.SECONDS)).isTrue();
                    return List.of(candidate);
                });
        String firstOwner = patientToken();
        String secondOwner = patientToken();
        String firstPath = createDraft(firstOwner);
        String secondPath = createDraft(secondOwner);
        mvc.perform(draftUpdate(firstPath, firstOwner, validDraft())).andExpect(status().isOk());
        mvc.perform(draftUpdate(secondPath, secondOwner, validDraft())).andExpect(status().isOk());
        try (var fastApi = new TriageHttpStub(200, "{\"urgencyScore\":45}", Duration.ZERO);
             var executor = Executors.newFixedThreadPool(2)) {
            TriageEngine remote = fastApi.engine(Duration.ofSeconds(2));
            doAnswer(call -> remote.score(call.getArgument(0))).when(engine).score(any());
            var first = executor.submit(() -> mvc.perform(bearer(post(firstPath + "/submit"), firstOwner))
                    .andExpect(status().isOk()).andReturn());
            var second = executor.submit(() -> mvc.perform(bearer(post(secondPath + "/submit"), secondOwner))
                    .andExpect(status().isOk()).andReturn());
            first.get(25, TimeUnit.SECONDS);
            second.get(25, TimeUnit.SECONDS);
            assertThat(fastApi.requests()).hasSize(2);
        }
        var ids = List.of(appointmentId(firstPath), appointmentId(secondPath));
        assertThat(ids.stream().map(id -> appointments.findById(id).orElseThrow().getStatus()))
                .containsExactlyInAnyOrder(AppointmentStatus.AWAITING_PATIENT_RESPONSE, AppointmentStatus.AWAITING_PROPOSAL);
        assertThat(reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId())))
                .singleElement().satisfies(hold -> assertThat(ids).contains(hold.getAppointmentId()));
        ids.forEach(id -> assertThat(assessments.findByAppointmentId(id)).singleElement().satisfies(
                assessment -> assertThat(assessment.getResult().orElseThrow().urgencyScore().value()).isEqualTo(45)));
        verify(engine, times(2)).score(any());
    }

    @ParameterizedTest
    @CsvSource({
            "503, 0, ASSESSMENT_UNAVAILABLE",
            "200, 0, ASSESSMENT_INVALID",
            "200, 3000, ASSESSMENT_UNAVAILABLE"
    })
    void remoteFailurePersistsPendingReviewWithoutAProposalOrHold(
            int statusCode, int delayMs, TriageReasonCode reason) throws Exception {
        doReturn(true).when(holds).enabled();
        var resources = bookingResources();
        String owner = patientToken();
        String path = createDraft(owner);
        mvc.perform(draftUpdate(path, owner, validDraft())).andExpect(status().isOk());
        String body = delayMs > 0 ? "{\"urgencyScore\":45}" : "{}";
        try (var fastApi = new TriageHttpStub(statusCode, body, Duration.ofMillis(delayMs))) {
            TriageEngine remote = fastApi.engine(Duration.ofMillis(delayMs > 0 ? 500 : 2000));
            doAnswer(call -> remote.score(call.getArgument(0))).when(engine).score(any());

            mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("TRIAGE_PENDING"));
            assertThat(fastApi.requests()).hasSize(1);
        }
        String id = appointmentId(path);
        var stored = appointments.findById(id).orElseThrow();
        assertThat(stored.getProposal()).isNull();
        assertThat(stored.getReservationId()).isNull();
        assertThat(reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId()))).isEmpty();
        assertThat(assessments.findByAppointmentId(id)).singleElement().satisfies(assessment -> {
            assertThat(assessment.getStatus()).isEqualTo(TriageAssessmentStatus.PENDING_REVIEW);
            assertThat(assessment.getResult()).isEmpty();
            assertThat(assessment.getAuditHistory().getLast().reasonCode()).isEqualTo(reason);
        });
        verifyNoInteractions(slots);
    }

    @Test
    void skipsConfirmedPatientOverlapBeforeRankingAndHoldsTheAdjacentSlot() throws Exception {
        doReturn(true).when(holds).enabled();
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var originalResources = bookingResources();
        var otherResources = bookingResources();
        var overlapping = bookingSlot(10, 15);
        var adjacent = new TimeSlot(overlapping.endTime(), overlapping.endTime().plusMinutes(15));
        confirm(offered(patient, VisitType.LAB, originalResources, overlapping), owner);

        FacilityRepository candidateFacilities = mock(FacilityRepository.class);
        RoomRepository candidateRooms = mock(RoomRepository.class);
        StaffRepository candidateStaff = mock(StaffRepository.class);
        ResourceAvailabilityService candidateAvailability = mock(ResourceAvailabilityService.class);
        var facility = facilities.findById(otherResources.facilityId()).orElseThrow();
        var room = rooms.findById(otherResources.roomId()).orElseThrow();
        var nurse = staff.findById(otherResources.nurseId()).orElseThrow();
        when(candidateFacilities.findActive()).thenReturn(List.of(facility));
        when(candidateRooms.findActiveByFacilityId(otherResources.facilityId())).thenReturn(List.of(room));
        when(candidateStaff.findActiveByType(StaffType.NURSE)).thenReturn(List.of(nurse));
        when(candidateAvailability.isAvailable(any(), any())).thenAnswer(call -> {
            TimeSlot slot = call.getArgument(1);
            return (slot.equals(overlapping) || slot.equals(adjacent))
                    && resourceAvailability.isAvailable(call.getArgument(0), slot);
        });
        var generator = new SlotGenerationService(new VisitSchedulingPolicy(), new ClinicSchedulingPolicy(),
                candidateAvailability, candidateStaff, candidateFacilities, candidateRooms);
        assertThat(generator.generate(VisitType.LAB, null, BOOKING_NOW, BOOKING_DAY, BOOKING_DAY, 2))
                .extracting(AppointmentProposal::timeSlot).containsExactly(overlapping, adjacent);
        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1)))
                .thenAnswer(call -> generator.generate(call.getArgument(0), call.getArgument(1),
                        call.getArgument(2), call.getArgument(3), call.getArgument(4), call.getArgument(5)));
        when(slots.generateAvoidingPatientSlots(eq(VisitType.LAB), any(), any(), any(), any(), eq(1),
                isNull(), eq(List.of(overlapping)), eq(false)))
                .thenAnswer(call -> generator.generateAvoidingPatientSlots(call.getArgument(0), call.getArgument(1),
                        call.getArgument(2), call.getArgument(3), call.getArgument(4), call.getArgument(5),
                        call.getArgument(6), call.getArgument(7), call.getArgument(8)));

        var proposed = submitHeldLab(owner).getProposal();
        assertThat(proposed.timeSlot()).isEqualTo(adjacent);
        assertThat(proposed.nurseId()).isEqualTo(otherResources.nurseId());
        assertThat(proposed.roomId()).isEqualTo(otherResources.roomId());
        assertThat(reservations.findById(proposed.holdId()).orElseThrow().getStatus())
                .isEqualTo(ResourceReservationStatus.HELD);
        verify(slots).generateAvoidingPatientSlots(eq(VisitType.LAB), any(), any(), any(), any(), eq(1),
                isNull(), eq(List.of(overlapping)), eq(false));
        verifyNoMoreInteractions(slots);
    }

    @Test
    void simultaneousSubmissionsForTheSamePatientSkipOverlappingSlotsWithDifferentAllocations() throws Exception {
        doReturn(true).when(holds).enabled();
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var firstResources = bookingResources();
        var secondResources = bookingResources(facilities.findById(firstResources.facilityId()).orElseThrow());
        var firstSlot = bookingSlot(10, 15);
        var adjacentSlot = new TimeSlot(firstSlot.endTime(), firstSlot.endTime().plusMinutes(15));
        var first = new AppointmentProposal(firstSlot, null, firstResources.nurseId(),
                firstResources.roomId(), firstResources.facilityId());
        var adjacent = new AppointmentProposal(adjacentSlot, null, secondResources.nurseId(),
                secondResources.roomId(), secondResources.facilityId());
        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1))).thenReturn(List.of(first));
        when(slots.generateAvoidingPatientSlots(eq(VisitType.LAB), any(), any(), any(), any(), eq(1),
                isNull(), eq(List.of(firstSlot)), eq(false))).thenAnswer(call -> {
            assertThat(resourceAvailability.isAvailable(new ResourceReference(ROOM, secondResources.roomId()), firstSlot))
                    .isTrue();
            assertThat(resourceAvailability.isAvailable(new ResourceReference(NURSE, secondResources.nurseId()), firstSlot))
                    .isTrue();
            return List.of(adjacent);
        });

        var start = new CyclicBarrier(2);
        doAnswer(invocation -> {
            start.await(10, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        }).when(AopTestUtils.<BookingLocks>getUltimateTargetObject(bookingLocks)).acquire(eq(patient), eq(List.of()));
        try (var executor = Executors.newFixedThreadPool(2)) {
            var firstSubmission = executor.submit(() -> submitHeldLab(owner));
            var secondSubmission = executor.submit(() -> submitHeldLab(owner));
            var offers = List.of(firstSubmission.get(20, TimeUnit.SECONDS), secondSubmission.get(20, TimeUnit.SECONDS));
            assertThat(offers).extracting(offer -> offer.getProposal().timeSlot())
                    .containsExactlyInAnyOrder(firstSlot, adjacentSlot);
            for (var offer : offers) {
                var hold = reservations.findById(offer.getProposal().holdId()).orElseThrow();
                assertThat(hold.getStatus()).isEqualTo(ResourceReservationStatus.HELD);
                assertThat(hold.getAppointmentId()).isEqualTo(offer.getAppointmentId());
            }
        }
        verify(slots).generateAvoidingPatientSlots(eq(VisitType.LAB), any(), any(), any(), any(), eq(1),
                isNull(), eq(List.of(firstSlot)), eq(false));
    }

    @Test
    void automaticallySubmitsPlannedProposalAndOnlyTheOwnerCanReadIt() throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        var start = LocalDate.now().plusDays(7).atTime(10, 0);
        AppointmentProposal candidate = new AppointmentProposal(
                new TimeSlot(start, start.plusMinutes(15)), null, "nurse-1", "room-1", "facility-1");
        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1))).thenReturn(List.of(candidate));
        String draft = validDraft()
                .replace("\"CONSULTATION\"", "\"LAB\"")
                .replace("\"automatedTriageAccepted\":true", "\"automatedTriageAccepted\":false");

        mvc.perform(draftUpdate(path, owner, draft)).andExpect(status().isOk());
        mvc.perform(bearer(post(path + "/submit"), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PATIENT_RESPONSE"))
                .andExpect(jsonPath("$.proposal.nurseId").value("nurse-1"))
                .andExpect(jsonPath("$.resourceRequirements.requiredResources").value(contains("DOCTOR")));
        mvc.perform(bearer(get(path), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PATIENT_RESPONSE"))
                .andExpect(jsonPath("$.proposal.startTime").isNotEmpty())
                .andExpect(jsonPath("$.proposal.endTime").isNotEmpty())
                .andExpect(jsonPath("$.proposal.facilityId").value("facility-1"))
                .andExpect(jsonPath("$.proposal.nurseId").value("nurse-1"))
                .andExpect(jsonPath("$.proposal.doctorId").doesNotHaveJsonPath())
                .andExpect(jsonPath("$..urgencyScore").isEmpty())
                .andExpect(jsonPath("$..urgencyBand").isEmpty())
                .andExpect(jsonPath("$..auditHistory").isEmpty());
        expectNotFound(bearer(get(path), patientToken()));
        verifyNoInteractions(assessments, engine);
    }

    @ParameterizedTest
    @CsvSource({"CONSULTATION,30", "FOLLOW_UP,15"})
    void consentingSubmissionRunsTriageAndScheduleGeneration(VisitType visitType, int duration) throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        SlotGenerationService generator = generatorWithOneAvailableSlot();
        when(slots.generateEarliest(eq(visitType), any(), any(), any(), any(), eq(1))).thenAnswer(call ->
                generator.generateEarliest(call.getArgument(0), call.getArgument(1), call.getArgument(2),
                        call.getArgument(3), call.getArgument(4), call.getArgument(5)));
        mvc.perform(draftUpdate(path, owner, validDraft()
                .replace("\"CONSULTATION\"", "\"" + visitType + "\""))).andExpect(status().isOk());
        mvc.perform(bearer(post(path + "/submit"), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PATIENT_RESPONSE"))
                .andExpect(jsonPath("$.proposal.doctorId").value("doctor-1"))
                .andExpect(jsonPath("$..urgencyScore").isEmpty())
                .andExpect(jsonPath("$..urgencyBand").isEmpty())
                .andExpect(jsonPath("$..auditHistory").isEmpty());

        mvc.perform(bearer(get(path), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PATIENT_RESPONSE"))
                .andExpect(jsonPath("$.proposal.doctorId").value("doctor-1"))
                .andExpect(jsonPath("$.proposal.nurseId").doesNotHaveJsonPath())
                .andExpect(jsonPath("$..urgencyScore").isEmpty())
                .andExpect(jsonPath("$..urgencyBand").isEmpty())
                .andExpect(jsonPath("$..auditHistory").isEmpty());
        expectNotFound(bearer(get(path), patientToken()));
        mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isConflict());

        var stored = appointments.findById(appointmentId(path)).orElseThrow();
        assertThat(stored.getProposal().timeSlot().duration().toMinutes()).isEqualTo(duration);
        assertThat(assessments.findByAppointmentId(stored.getAppointmentId())).singleElement()
                .satisfies(assessment -> {
                    assertThat(assessment.getStatus()).isEqualTo(TriageAssessmentStatus.COMPLETED);
                    assertThat(assessment.getResult().orElseThrow().urgencyScore().value()).isEqualTo(50);
                });
        verify(engine).score(new TriageEngine.Input(visitType, "Synthetic visit", null, null,
                30, null, null, false, null, null));
    }

    private static SlotGenerationService generatorWithOneAvailableSlot() {
        var facility = Facility.create("facility-1", "Synthetic clinic");
        FacilityRepository facilities = mock(FacilityRepository.class);
        RoomRepository rooms = mock(RoomRepository.class);
        StaffRepository clinicians = mock(StaffRepository.class);
        ResourceAvailabilityService availability = mock(ResourceAvailabilityService.class);
        when(facilities.findActive()).thenReturn(List.of(facility));
        when(rooms.findActiveByFacilityId("facility-1"))
                .thenReturn(List.of(Room.create("room-1", "Synthetic room", facility)));
        when(clinicians.findActiveByType(StaffType.DOCTOR))
                .thenReturn(List.of(new Staff("doctor-1", "Synthetic doctor", "doctor@example.test", StaffType.DOCTOR)));
        LocalDateTime onlyStart = LocalDate.now().plusDays(7)
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).atTime(10, 0);
        when(availability.isAvailable(any(), any())).thenAnswer(call ->
                call.<TimeSlot>getArgument(1).startTime().equals(onlyStart));
        return new SlotGenerationService(
                new VisitSchedulingPolicy(), new ClinicSchedulingPolicy(), availability, clinicians, facilities, rooms);
    }

    @ParameterizedTest
    @CsvSource({
            "30,AWAITING_PROPOSAL", "50,AWAITING_PROPOSAL", "61,REFERRED_TO_CLINICAL_STAFF",
            "81,REFERRED_TO_CLINICAL_STAFF", "101,TRIAGE_PENDING", "-1,TRIAGE_PENDING"
    })
    void submitPreservesNoSlotReferralAndEngineFailureOutcomes(int score, String expectedStatus) throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        mvc.perform(draftUpdate(path, owner, validDraft())).andExpect(status().isOk());
        if (score == -1) {
            doThrow(new TriageEngineUnavailableException("Synthetic outage")).when(engine).score(any());
        } else {
            doReturn(score).when(engine).score(any());
        }
        if (score == 61) {
            when(slots.generate(eq(VisitType.CONSULTATION), any(), any(), any(), any(), eq(1))).thenAnswer(call -> {
                LocalDateTime now = call.getArgument(2);
                assertThat(call.<LocalDate>getArgument(3)).isEqualTo(now.toLocalDate());
                assertThat(call.<LocalDate>getArgument(4)).isEqualTo(now.toLocalDate());
                return List.of();
            });
        }
        mvc.perform(bearer(post(path + "/submit"), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.proposal").doesNotHaveJsonPath())
                .andExpect(jsonPath("$..urgencyScore").isEmpty())
                .andExpect(jsonPath("$..urgencyBand").isEmpty())
                .andExpect(jsonPath("$..auditHistory").isEmpty());

        assertThat(appointments.findById(appointmentId(path)).orElseThrow().getStatus().name()).isEqualTo(expectedStatus);
        assertThat(assessments.findByAppointmentId(appointmentId(path))).singleElement().satisfies(assessment -> {
            if (score == -1 || score == 101) {
                assertThat(assessment.getStatus()).isEqualTo(TriageAssessmentStatus.PENDING_REVIEW);
                assertThat(assessment.getResult()).isEmpty();
                assertThat(assessment.getAuditHistory().getLast().reasonCode()).isEqualTo(score == -1
                        ? TriageReasonCode.ASSESSMENT_UNAVAILABLE : TriageReasonCode.ASSESSMENT_INVALID);
            } else {
                assertThat(assessment.getStatus()).isEqualTo(TriageAssessmentStatus.COMPLETED);
                assertThat(assessment.getResult().orElseThrow().urgencyScore().value()).isEqualTo(score);
            }
        });
        if (score == 61) {
            verify(slots).generate(eq(VisitType.CONSULTATION), any(), any(), any(), any(), eq(1));
        } else if (score >= 81 || score == -1) {
            verifyNoInteractions(slots);
        }
    }

    @Test
    void competingPatientSubmissionsCommitOnlyOneAssessmentAndProposal() throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        mvc.perform(draftUpdate(path, owner, validDraft())).andExpect(status().isOk());
        var winner = proposalFor("winning-doctor");
        var loser = proposalFor("stale-doctor");
        TransactionTemplate competing = new TransactionTemplate(transactionManager);
        competing.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        when(slots.generateEarliest(eq(VisitType.CONSULTATION), any(), any(), any(), any(), eq(1))).thenAnswer(call -> {
            competing.executeWithoutResult(ignored -> {
                try {
                    mvc.perform(bearer(post(path + "/submit"), owner))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.proposal.doctorId").value("winning-doctor"));
                } catch (Exception failure) {
                    throw new AssertionError("Competing submission failed", failure);
                }
            });
            return List.of(loser);
        }).thenReturn(List.of(winner));

        mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isConflict());

        assertThat(appointments.findById(appointmentId(path)).orElseThrow().getProposal()).isEqualTo(winner);
        assertThat(assessments.findByAppointmentId(appointmentId(path))).hasSize(1);
    }

    @Test
    void failedProposalWriteRollsBackThePatientSubmissionAndAssessment() throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        mvc.perform(draftUpdate(path, owner, validDraft())).andExpect(status().isOk());
        String id = appointmentId(path);
        var original = appointments.findById(id).orElseThrow().snapshot();
        when(slots.generateEarliest(eq(VisitType.CONSULTATION), any(), any(), any(), any(), eq(1)))
                .thenReturn(List.of(proposalFor("doctor-1")));
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> transaction.executeWithoutResult(ignored -> {
            entityManager.createNativeQuery("""
                    alter table {h-schema}appointments add constraint reject_patient_proposal
                    check (status <> 'AWAITING_PATIENT_RESPONSE') not valid
                    """).executeUpdate();
            try {
                mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isOk());
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        })).isInstanceOf(DataIntegrityViolationException.class).hasStackTraceContaining("reject_patient_proposal");

        assertThat(appointments.findById(id).orElseThrow().snapshot()).isEqualTo(original);
        assertThat(assessments.findByAppointmentId(id)).isEmpty();
    }

    private static AppointmentProposal proposalFor(String doctorId) {
        LocalDateTime start = LocalDate.now().plusDays(7).atTime(10, 0);
        return new AppointmentProposal(new TimeSlot(start, start.plusMinutes(30)), doctorId, null, "room", "facility");
    }

    @Test
    void acceptsProposalAtomicallyAndShowsTheConfirmedBookingOnlyToTheOwner() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var appointment = offered(patient, VisitType.PROCEDURE, resources, bookingSlot(10, 45));

        mvc.perform(bearer(get(APPOINTMENTS + "/" + appointment.getAppointmentId()), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proposal.facilityName").value("Synthetic booking clinic"))
                .andExpect(jsonPath("$.proposal.doctorName").value("Synthetic clinician"))
                .andExpect(jsonPath("$.proposal.nurseName").value("Synthetic clinician"))
                .andExpect(jsonPath("$.proposal.roomName").value("Synthetic booking room"));

        mvc.perform(proposalAction(appointment, "accept", owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.booking.appointmentNumber").isNotEmpty())
                .andExpect(jsonPath("$.booking.confirmedAt").isNotEmpty())
                .andExpect(jsonPath("$.booking.slot.doctorId").value(resources.doctorId()))
                .andExpect(jsonPath("$.booking.slot.nurseId").value(resources.nurseId()))
                .andExpect(jsonPath("$.booking.slot.roomName").value("Synthetic booking room"))
                .andExpect(jsonPath("$.proposal").doesNotHaveJsonPath())
                .andExpect(jsonPath("$..urgencyScore").isEmpty())
                .andExpect(jsonPath("$..urgencyBand").isEmpty())
                .andExpect(jsonPath("$..auditHistory").isEmpty());

        var confirmed = appointments.findById(appointment.getAppointmentId()).orElseThrow();
        var reservation = reservations.findById(confirmed.getReservationId()).orElseThrow();
        assertThat(reservation.getAppointmentId()).isEqualTo(confirmed.getAppointmentId());
        assertThat(reservation.getTimeSlot()).isEqualTo(appointment.getProposal().timeSlot());
        assertThat(reservation.getResourceIds()).isEqualTo(Map.of(FACILITY, resources.facilityId(),
                ROOM, resources.roomId(), DOCTOR, resources.doctorId(), NURSE, resources.nurseId()));
        assertThat(confirmed.getConfirmedAt()).isEqualTo(BOOKING_NOW);
        mvc.perform(bearer(get(APPOINTMENTS + "/" + appointment.getAppointmentId()), owner))
                .andExpect(jsonPath("$.booking.appointmentNumber").value(confirmed.getAppointmentNumber()));
        mvc.perform(proposalAction(appointment, "accept", owner)).andExpect(status().isConflict());
        mvc.perform(proposalAction(confirmed, "accept", owner)).andExpect(status().isConflict());
        expectNotFound(proposalAction(confirmed, "accept", patientToken()));
        assertThat(reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId()))).hasSize(1);

        facilities.save(facilities.findById(resources.facilityId()).orElseThrow().deactivate());
        var retiredDoctor = new Staff(resources.doctorId(), "Retired clinician", "retired@example.test", StaffType.DOCTOR);
        retiredDoctor.deactivate();
        when(staff.findById(resources.doctorId())).thenReturn(Optional.of(retiredDoctor));
        String path = APPOINTMENTS + "/" + confirmed.getAppointmentId();
        mvc.perform(bearer(get(path), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.booking.slot.facilityName").value("Synthetic booking clinic"))
                .andExpect(jsonPath("$.booking.slot.doctorName").value("Retired clinician"));
        mvc.perform(bearer(get(APPOINTMENTS), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].booking.slot.facilityName").value("Synthetic booking clinic"));
        expectNotFound(bearer(get(path), patientToken()));
    }

    @Test
    void patientCatalogsRequirePatientAuthenticationAndExposeOnlyOptionFields() throws Exception {
        String owner = patientToken();
        String office = staffToken(UserRole.OFFICE_STAFF);
        String doctors = "/api/patient/doctors";
        String locations = "/api/patient/facilities";
        for (String path : List.of(doctors, locations)) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(bearer(get(path), "invalid")).andExpect(status().isUnauthorized());
            mvc.perform(bearer(get(path), office)).andExpect(status().isForbidden());
        }
        when(staff.findActiveByType(StaffType.DOCTOR)).thenReturn(List.of());
        mvc.perform(bearer(get(doctors), owner)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        when(staff.findActiveByType(StaffType.DOCTOR)).thenReturn(List.of(
                new Staff("dr-b", "Same Name", "b@example.test", StaffType.DOCTOR),
                new Staff("dr-a", "Same Name", "a@example.test", StaffType.DOCTOR, " Cardiology ")));
        mvc.perform(bearer(get(doctors), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].doctorId", contains("dr-a", "dr-b")))
                .andExpect(jsonPath("$[0].specialization").value("Cardiology"))
                .andExpect(jsonPath("$[1].specialization").value(nullValue()))
                .andExpect(jsonPath("$..email").isEmpty());
        String active = UUID.randomUUID().toString();
        String inactive = UUID.randomUUID().toString();
        facilities.save(Facility.create(active, "00 Active clinic"));
        facilities.save(Facility.create(inactive, "00 Closed clinic").deactivate());
        mvc.perform(bearer(get(locations), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].facilityId").value(active))
                .andExpect(jsonPath("$[0].name").value("00 Active clinic"))
                .andExpect(jsonPath("$[?(@.facilityId == '%s')]".formatted(inactive)).isEmpty());
    }

    @Test
    void draftResourcePreferencesRoundTripWithoutChangingTheSavedTimeWindow() throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        mvc.perform(draftUpdate(path, owner, """
                {"preferences":{"preferredDoctorId":"saved-doctor","preferredFacilityId":"saved-facility",
                 "preferredStartTime":"09:30:00.000000123","preferredEndTime":"12:01:02.123456789"}}
                """)).andExpect(status().isOk());
        mvc.perform(bearer(get(path), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.preferences.preferredDoctorId").value("saved-doctor"))
                .andExpect(jsonPath("$.preferences.preferredFacilityId").value("saved-facility"))
                .andExpect(jsonPath("$.preferences.preferredStartTime").value("09:30:00.000000123"))
                .andExpect(jsonPath("$.preferences.preferredEndTime").value("12:01:02.123456789"));
    }

    @Test
    void rejectsAndReplacesTheProposalSkippingItsIntervalBeforeRanking() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var appointment = offered(patient, VisitType.LAB, resources, bookingSlot(9, 15));
        Staff nurse = staff.findById(resources.nurseId()).orElseThrow();
        when(staff.findActiveByType(StaffType.NURSE)).thenReturn(List.of(nurse));
        SlotGenerationService generator = new SlotGenerationService(new VisitSchedulingPolicy(),
                new ClinicSchedulingPolicy(), resourceAvailability, staff, facilities, rooms);
        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1), any(TimeSlot.class)))
                .thenAnswer(call -> generator.generate(call.getArgument(0), call.getArgument(1), call.getArgument(2),
                        call.getArgument(3), call.getArgument(4), call.getArgument(5), call.getArgument(6)));
        mvc.perform(proposalAction(appointment, "reject", owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PROPOSAL_REJECTED"));
        var rejected = appointments.findById(appointment.getAppointmentId()).orElseThrow();
        bookingTime.set(BOOKING_NOW.plusSeconds(1).toInstant(ZoneOffset.UTC));
        mvc.perform(proposalAction(rejected, "alternative", owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AWAITING_PATIENT_RESPONSE"));

        var alternative = appointments.findById(appointment.getAppointmentId()).orElseThrow();
        assertThat(alternative.getProposal().timeSlot()).isEqualTo(
                new TimeSlot(BOOKING_DAY.atTime(9, 15), BOOKING_DAY.atTime(9, 30)));
        mvc.perform(proposalAction(appointment, "accept", owner)).andExpect(status().isConflict());
        assertThat(reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId()))).isEmpty();
        verifyNoInteractions(assessments, engine);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void urgentAlternativeUsesOnlyTodayAndRefersIfNoOtherSlotFits(boolean available) throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var appointment = offered(patient, VisitType.CONSULTATION, resources, bookingSlot(10, 30));
        Instant scored = BOOKING_NOW.minusHours(1).toInstant(ZoneOffset.UTC);
        var assessment = TriageAssessment.start(UUID.randomUUID().toString(), appointment.getAppointmentId(), scored)
                .complete(new TriageResult(new UrgencyScore(61)), scored);
        assessments.save(assessment);
        var original = appointment.getProposal();
        when(slots.generate(eq(VisitType.CONSULTATION), any(), any(), eq(BOOKING_DAY), eq(BOOKING_DAY),
                eq(1), eq(original.timeSlot()))).thenReturn(available ? List.of(new AppointmentProposal(
                        bookingSlot(11, 30), resources.doctorId(), null, resources.roomId(), resources.facilityId()))
                        : List.of());
        mvc.perform(proposalAction(appointment, "reject", owner)).andExpect(status().isOk());
        var rejected = appointments.findById(appointment.getAppointmentId()).orElseThrow();
        bookingTime.set(BOOKING_NOW.plusSeconds(1).toInstant(ZoneOffset.UTC));
        mvc.perform(proposalAction(rejected, "alternative", owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(available ? "AWAITING_PATIENT_RESPONSE" : "REFERRED_TO_CLINICAL_STAFF"))
                .andExpect(jsonPath("$..urgencyScore").isEmpty());
        verify(slots).generate(eq(VisitType.CONSULTATION), any(), any(), eq(BOOKING_DAY), eq(BOOKING_DAY),
                eq(1), eq(original.timeSlot()));
        assertThat(assessments.findByAppointmentId(appointment.getAppointmentId())).singleElement().satisfies(stored ->
                assertThat(stored.getAuditHistory()).isEqualTo(assessment.getAuditHistory()));
        verifyNoInteractions(engine);
    }

    @ParameterizedTest
    @ValueSource(strings = {"doctor", "nurse", "room", "patient", "shared-facility"})
    void racesTwoBookingsWithSameSlot(String shared) throws Exception {
        var firstResources = bookingResources();
        var secondResources = bookingResources(facilities.findById(firstResources.facilityId()).orElseThrow());
        var secondSelection = new BookingResources(firstResources.facilityId(),
                shared.equals("room") ? firstResources.roomId() : secondResources.roomId(),
                shared.equals("doctor") ? firstResources.doctorId() : secondResources.doctorId(),
                shared.equals("nurse") ? firstResources.nurseId() : secondResources.nurseId());
        String firstPatient = UUID.randomUUID().toString();
        String secondPatient = shared.equals("patient") ? firstPatient : UUID.randomUUID().toString();
        var first = offered(firstPatient, VisitType.PROCEDURE, firstResources, bookingSlot(10, 45));
        var second = offered(secondPatient, VisitType.PROCEDURE, secondSelection, bookingSlot(10, 45));
        String firstOwner = patientToken(firstPatient);
        String secondOwner = patientToken(secondPatient);
        CyclicBarrier beforeLocks = new CyclicBarrier(2);
        doAnswer(invocation -> {
            beforeLocks.await(10, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        }).when(AopTestUtils.<BookingLocks>getUltimateTargetObject(bookingLocks)).acquire(any(), any());

        try (var executor = Executors.newFixedThreadPool(2)) {
            var firstResult = executor.submit(() -> mvc.perform(proposalAction(first, "accept", firstOwner))
                    .andReturn().getResponse().getStatus());
            var secondResult = executor.submit(() -> mvc.perform(proposalAction(second, "accept", secondOwner))
                    .andReturn().getResponse().getStatus());
            assertThat(List.of(firstResult.get(15, TimeUnit.SECONDS), secondResult.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, shared.equals("shared-facility") ? 200 : 409);
        }

        var firstStored = appointments.findById(first.getAppointmentId()).orElseThrow();
        var secondStored = appointments.findById(second.getAppointmentId()).orElseThrow();
        assertThat(List.of(firstStored.getStatus(), secondStored.getStatus())).containsExactlyInAnyOrder(
                AppointmentStatus.CONFIRMED, shared.equals("shared-facility")
                        ? AppointmentStatus.CONFIRMED : AppointmentStatus.AWAITING_PROPOSAL);
        assertThat(reservations.findActiveByResource(new ResourceReference(FACILITY, firstResources.facilityId())))
                .hasSize(shared.equals("shared-facility") ? 2 : 1);
    }

    @Test
    void adjacentAppointmentsCanUseTheSamePatientAndResources() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var first = offered(patient, VisitType.PROCEDURE, resources, bookingSlot(10, 45));
        var secondStart = first.getProposal().timeSlot().endTime();
        var second = offered(patient, VisitType.PROCEDURE, resources,
                new TimeSlot(secondStart, secondStart.plusMinutes(45)));
        mvc.perform(proposalAction(first, "accept", owner)).andExpect(status().isOk());
        mvc.perform(proposalAction(second, "accept", owner)).andExpect(status().isOk());

        assertThat(reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId()))).hasSize(2);
    }

    @Test
    void rechecksTimeAfterLocksAndRejectsAnExpiredSlot() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var appointment = offered(patient, VisitType.LAB, resources, bookingSlot(10, 15));
        doAnswer(invocation -> {
            invocation.callRealMethod();
            bookingTime.set(appointment.getProposal().timeSlot().startTime().toInstant(ZoneOffset.UTC));
            return null;
        }).when(AopTestUtils.<BookingLocks>getUltimateTargetObject(bookingLocks)).acquire(any(), any());

        mvc.perform(proposalAction(appointment, "accept", owner)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The proposed appointment time has expired"));

        assertThat(appointments.findById(appointment.getAppointmentId()).orElseThrow().snapshot())
                .isEqualTo(appointment.snapshot());
        assertThat(reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId()))).isEmpty();
    }

    @Test
    void mismatchedRoomCommitsTheResetBeforeConflictAndCanRequestAnAlternative() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var other = bookingResources();
        var appointment = offered(patient, VisitType.LAB,
                new BookingResources(resources.facilityId(), other.roomId(), resources.doctorId(), resources.nurseId()),
                bookingSlot(10, 15));
        mvc.perform(proposalAction(appointment, "accept", owner)).andExpect(status().isConflict());
        var reset = appointments.findById(appointment.getAppointmentId()).orElseThrow();
        assertThat(reset.getStatus()).isEqualTo(AppointmentStatus.AWAITING_PROPOSAL);
        assertThat(reset.getProposal()).isNull();
        when(slots.generate(eq(VisitType.LAB), any(), any(), any(), any(), eq(1))).thenReturn(List.of(
                new AppointmentProposal(bookingSlot(11, 15), null, resources.nurseId(), resources.roomId(), resources.facilityId())));
        mvc.perform(proposalAction(reset, "alternative", owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_PATIENT_RESPONSE"));
    }

    @Test
    void rollsBackReservationWhenConfirmationCannotBeSaved() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var appointment = offered(patient, VisitType.PROCEDURE, resources, bookingSlot(10, 45));
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        assertThatThrownBy(() -> transaction.executeWithoutResult(ignored -> {
            entityManager.createNativeQuery("""
                    alter table {h-schema}appointments add constraint reject_booking_confirmation
                    check (status <> 'CONFIRMED') not valid
                    """).executeUpdate();
            try {
                mvc.perform(proposalAction(appointment, "accept", owner)).andExpect(status().isOk());
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        })).isInstanceOf(DataIntegrityViolationException.class).hasStackTraceContaining("reject_booking_confirmation");
        assertThat(appointments.findById(appointment.getAppointmentId()).orElseThrow().snapshot())
                .isEqualTo(appointment.snapshot());
        assertThat(reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId()))).isEmpty();
        assertThat(notifications.findByPatientId(patient, 0, 10).items()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"accept", "reject", "alternative"})
    void proposalActionsEnforceJwtRoleOwnershipAndValidBody(String action) throws Exception {
        String owner = patientToken();
        String path = createDraft(owner) + "/proposal/" + action;
        var content = MediaType.APPLICATION_JSON;
        String body = "{\"expectedUpdatedAt\":\"" + BOOKING_NOW + "\"}";
        mvc.perform(post(path).contentType(content).content(body)).andExpect(status().isUnauthorized());
        mvc.perform(bearer(post(path), "invalid").contentType(content).content(body)).andExpect(status().isUnauthorized());
        String staffId = UUID.randomUUID().toString();
        when(staff.findById(staffId)).thenReturn(Optional.of(
                new Staff(staffId, "Synthetic staff", "staff@example.test", StaffType.OFFICE_STAFF)));
        String office = tokenFor(staffId, AccountHolderType.STAFF, UserRole.OFFICE_STAFF);
        mvc.perform(bearer(post(path), office).contentType(content).content(body)).andExpect(status().isForbidden());
        expectNotFound(bearer(post(path), patientToken()).contentType(content).content(body));
        mvc.perform(bearer(post(path), owner).contentType(content).content("{}")).andExpect(status().isBadRequest());
        verifyNoInteractions(bookingLocks);
    }

    @ParameterizedTest
    @ValueSource(longs = {-1, 0, 1})
    void cancellationEnforcesCutoffAndPreservesBookingHistory(long cutoffOffset) throws Exception {
        var resources = bookingResources();
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var slot = lifecycleSlot(10, 15);
        var booking = confirm(offered(patient, VisitType.LAB, resources, slot), owner);
        var now = slot.startTime().minusDays(1).plusSeconds(cutoffOffset);
        setBookingTime(now);
        var cancel = cancelAction(booking, owner);
        if (cutoffOffset > 0) {
            mvc.perform(cancel).andExpect(status().isConflict());
            assertStillBooked(booking);
            return;
        }
        mvc.perform(cancel).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.booking.appointmentNumber").value(booking.getAppointmentNumber()))
                .andExpect(jsonPath("$.lifecycle.cancellationReason").value("Plans changed"))
                .andExpect(jsonPath("$.lifecycle.cancelledAt").exists());
        assertReleased(booking, now);
        assertThat(resourceAvailability.isAvailable(new ResourceReference(ROOM, resources.roomId()), slot)).isTrue();
        mvc.perform(cancelAction(stored(booking), owner)).andExpect(status().isConflict());
    }

    @Test
    void cancellationRechecksCutoffAfterLocks() throws Exception {
        var resources = bookingResources();
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var original = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(10, 15)), owner);
        var deadline = original.getProposal().timeSlot().startTime().minusDays(1);
        setBookingTime(deadline);
        doAnswer(invocation -> {
            invocation.callRealMethod();
            setBookingTime(deadline.plusSeconds(1));
            return null;
        }).when(AopTestUtils.<BookingLocks>getUltimateTargetObject(bookingLocks)).acquire(any(), any());
        mvc.perform(cancelAction(original, owner)).andExpect(status().isConflict());
        assertStillBooked(original);
    }

    @ParameterizedTest
    @ValueSource(strings = {"released", "wrong-booking"})
    void cancellationRejectsAnInconsistentReservation(String inconsistency) throws Exception {
        var resources = bookingResources();
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var original = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(10, 15)), owner);
        if (inconsistency.equals("released")) {
            var reservation = reservations.findById(original.getReservationId()).orElseThrow();
            reservations.save(reservation.release(BOOKING_NOW.plusSeconds(1)));
            mvc.perform(cancelAction(original, owner)).andExpect(status().isConflict());
            assertThat(stored(original).snapshot()).isEqualTo(original.snapshot());
            assertReleased(original, BOOKING_NOW.plusSeconds(1));
            return;
        }

        var other = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(11, 15)), owner);
        new TransactionTemplate(transactionManager).executeWithoutResult(ignored ->
                entityManager.createQuery("""
                        update AppointmentJpaEntity set reservationId = :wrong where appointmentId = :id
                        """).setParameter("wrong", other.getReservationId())
                        .setParameter("id", original.getAppointmentId()).executeUpdate());
        var inconsistent = stored(original);
        mvc.perform(cancelAction(inconsistent, owner)).andExpect(status().isConflict());
        assertThat(stored(original).snapshot()).isEqualTo(inconsistent.snapshot());
        assertStillBooked(other);
        assertThat(reservations.findById(original.getReservationId()).orElseThrow().getStatus())
                .isEqualTo(ResourceReservationStatus.RESERVED);
    }

    @Test
    void reschedulingSwapsReservationsAndPreservesOriginalBookingInHistory() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var original = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(10, 15)), owner);
        var replacement = offered(patient, VisitType.LAB, bookingResources(), lifecycleSlot(11, 15));
        var now = BOOKING_NOW.plusSeconds(1);
        setBookingTime(now);
        mvc.perform(rescheduleAction(original, replacement, owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.appointmentId").value(replacement.getAppointmentId()))
                .andExpect(jsonPath("$.originalAppointmentId").value(original.getAppointmentId()))
                .andExpect(jsonPath("$.urgencyScore").doesNotExist())
                .andExpect(jsonPath("$.urgencyBand").doesNotExist());
        assertReleased(original, now);
        assertStillBooked(stored(replacement));
        mvc.perform(bearer(get(APPOINTMENTS + "/history"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("RESCHEDULED"))
                .andExpect(jsonPath("$[0].booking.appointmentNumber").value(original.getAppointmentNumber()))
                .andExpect(jsonPath("$[0].lifecycle.replacementAppointmentId").value(replacement.getAppointmentId()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"same-id", "stale-original", "stale-replacement", "foreign", "visit-type",
            "overlap", "unavailable", "patient-overlap", "expired", "cutoff"})
    void rescheduleConflictPreservesOriginalAndReplacement(String problem) throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var original = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(10, 15)), owner);
        var replacementSlot = switch (problem) {
            case "overlap" -> original.getProposal().timeSlot();
            case "expired" -> bookingSlot(9, 15);
            case "visit-type" -> lifecycleSlot(11, 20);
            default -> lifecycleSlot(11, 15);
        };
        var replacement = problem.equals("same-id") ? original : offered(
                problem.equals("foreign") ? UUID.randomUUID().toString() : patient,
                problem.equals("visit-type") ? VisitType.IMMUNIZATION : VisitType.LAB, resources, replacementSlot);
        if (problem.equals("unavailable")) {
            String otherPatient = UUID.randomUUID().toString();
            confirm(offered(otherPatient, VisitType.LAB, resources, replacementSlot), patientToken(otherPatient));
        }
        if (problem.equals("patient-overlap")) {
            confirm(offered(patient, VisitType.LAB, bookingResources(), replacementSlot), owner);
        }
        if (problem.equals("expired")) {
            setBookingTime(replacementSlot.startTime());
        }
        if (problem.equals("cutoff")) {
            setBookingTime(original.getProposal().timeSlot().startTime().minusDays(1).plusSeconds(1));
        }
        var action = patientLifecycleAction(original, "reschedule", owner, """
                {"expectedUpdatedAt":"%s","replacementAppointmentId":"%s","replacementExpectedUpdatedAt":"%s"}
                """.formatted(revision(original, problem.equals("stale-original")), replacement.getAppointmentId(),
                revision(replacement, problem.equals("stale-replacement"))));
        mvc.perform(action).andExpect(problem.equals("foreign") ? status().isNotFound() : status().isConflict());
        assertStillBooked(original);
        assertThat(stored(replacement).snapshot()).isEqualTo(replacement.snapshot());
    }

    @ParameterizedTest
    @ValueSource(strings = {"cancel", "reschedule-original", "reschedule-replacement"})
    void lifecycleWritesRollBackAfterADatabaseWriteFailure(String operation) throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var original = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(10, 15)), owner);
        var replacement = offered(patient, VisitType.LAB, resources, lifecycleSlot(11, 15));
        setBookingTime(BOOKING_NOW.plusSeconds(1));
        var action = operation.equals("cancel") ? cancelAction(original, owner) : rescheduleAction(original, replacement, owner);
        String blockedStatus = switch (operation) {
            case "cancel" -> "CANCELLED";
            case "reschedule-original" -> "RESCHEDULED";
            default -> "CONFIRMED";
        };
        var transaction = new TransactionTemplate(transactionManager);
        assertThatThrownBy(() -> transaction.executeWithoutResult(ignored -> {
            entityManager.createNativeQuery("""
                    alter table {h-schema}appointments add constraint reject_lifecycle_write
                    check (status <> '%s') not valid
                    """.formatted(blockedStatus)).executeUpdate();
            try {
                mvc.perform(action).andExpect(status().isOk());
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        })).isInstanceOf(DataIntegrityViolationException.class).hasStackTraceContaining("reject_lifecycle_write");
        assertStillBooked(original);
        assertThat(stored(replacement).snapshot()).isEqualTo(replacement.snapshot());
        assertThat(reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId())))
                .extracting(reservation -> reservation.getAppointmentId()).containsExactly(original.getAppointmentId());
        assertThat(notifications.findByPatientId(patient, 0, 10).items())
                .extracting(com.patientportal.domain.notification.model.Notification::type)
                .containsExactly(Type.APPOINTMENT_CONFIRMED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"cancel", "accept", "competing-booking"})
    void reschedulingSharesBookingLocksWithConcurrentMutations(String operation) throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var original = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(10, 15)), owner);
        var replacementResources = bookingResources();
        var replacement = offered(patient, VisitType.LAB, replacementResources, lifecycleSlot(11, 15));
        String otherPatient = UUID.randomUUID().toString();
        var competing = offered(otherPatient, VisitType.LAB, replacementResources, replacement.getProposal().timeSlot());
        String otherOwner = patientToken(otherPatient);
        var now = BOOKING_NOW.plusSeconds(1);
        setBookingTime(now);
        var concurrent = switch (operation) {
            case "cancel" -> cancelAction(original, owner);
            case "accept" -> proposalAction(replacement, "accept", owner);
            default -> proposalAction(competing, "accept", otherOwner);
        };
        var beforeLocks = new CyclicBarrier(2);
        doAnswer(invocation -> {
            beforeLocks.await(10, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        }).when(AopTestUtils.<BookingLocks>getUltimateTargetObject(bookingLocks)).acquire(any(), any());

        int rescheduleStatus;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> mvc.perform(rescheduleAction(original, replacement, owner))
                    .andReturn().getResponse().getStatus());
            var second = executor.submit(() -> mvc.perform(concurrent).andReturn().getResponse().getStatus());
            rescheduleStatus = first.get(15, TimeUnit.SECONDS);
            assertThat(List.of(rescheduleStatus, second.get(15, TimeUnit.SECONDS))).containsExactlyInAnyOrder(200, 409);
        }
        var originalActive = reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId()));
        var replacementActive = reservations.findActiveByResource(new ResourceReference(ROOM, replacementResources.roomId()));
        if (rescheduleStatus == 200) {
            assertThat(stored(original).getStatus()).isEqualTo(AppointmentStatus.RESCHEDULED);
            assertReleased(original, now);
            assertStillBooked(stored(replacement));
            assertThat(originalActive).isEmpty();
            assertThat(replacementActive).hasSize(1);
        } else if (operation.equals("cancel")) {
            assertThat(stored(original).getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
            assertReleased(original, now);
            assertThat(stored(replacement).snapshot()).isEqualTo(replacement.snapshot());
            assertThat(originalActive).isEmpty();
            assertThat(replacementActive).isEmpty();
        } else {
            assertStillBooked(original);
            assertStillBooked(stored(operation.equals("accept") ? replacement : competing));
            assertThat(originalActive).hasSize(1);
            assertThat(replacementActive).hasSize(1);
            if (operation.equals("competing-booking")) {
                assertThat(stored(replacement).snapshot()).isEqualTo(replacement.snapshot());
            }
        }
    }

    @Test
    void listsOwnedBookingsByStartAndStableIdAtTheUpcomingBoundary() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        String otherPatient = UUID.randomUUID().toString();
        String otherOwner = patientToken(otherPatient);
        var resources = bookingResources();
        var early = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(9, 15)), owner);
        var tied = lifecycleSlot(11, 15);
        var firstCancelled = confirm(offered(patient, VisitType.LAB, resources, tied), owner);
        mvc.perform(cancelAction(firstCancelled, owner)).andExpect(status().isOk());
        var secondCancelled = confirm(offered(patient, VisitType.LAB, resources, tied), owner);
        mvc.perform(cancelAction(secondCancelled, owner)).andExpect(status().isOk());
        var later = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(13, 15)), owner);
        var next = confirm(offered(patient, VisitType.LAB, resources, lifecycleSlot(12, 15)), owner);
        confirm(offered(otherPatient, VisitType.LAB, bookingResources(), lifecycleSlot(12, 15)), otherOwner);
        createDraft(owner);
        offered(patient, VisitType.LAB, resources, lifecycleSlot(16, 15));
        setBookingTime(early.getProposal().timeSlot().startTime());

        var ties = List.of(firstCancelled.getAppointmentId(), secondCancelled.getAppointmentId()).stream().sorted().toList();
        mvc.perform(bearer(get(APPOINTMENTS + "/upcoming"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].appointmentId", contains(next.getAppointmentId(), later.getAppointmentId())));
        mvc.perform(bearer(get(APPOINTMENTS + "/history"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].appointmentId", contains(ties.get(0), ties.get(1), early.getAppointmentId())))
                .andExpect(jsonPath("$[2].status").value("CONFIRMED"))
                .andExpect(jsonPath("$[2].booking.appointmentNumber").value(early.getAppointmentNumber()))
                .andExpect(jsonPath("$[2].urgencyScore").doesNotExist())
                .andExpect(jsonPath("$[2].urgencyBand").doesNotExist())
                .andExpect(jsonPath("$[2].auditEvents").doesNotExist());
        mvc.perform(bearer(get(APPOINTMENTS + "/history"), otherOwner)).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"complete", "no-show"})
    void staffRecordsAttendanceOnlyAtTheAllowedTimeAndKeepsTheReservation(String action) throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        String office = staffToken(action.equals("complete") ? UserRole.OFFICE_STAFF : UserRole.ADMIN);
        var resources = bookingResources();
        var slot = lifecycleSlot(10, 15);
        var booking = confirm(offered(patient, VisitType.LAB, resources, slot), owner);
        var earliest = action.equals("complete") ? slot.startTime() : slot.endTime();
        setBookingTime(earliest.minusSeconds(1));
        mvc.perform(attendanceAction(booking, action, office)).andExpect(status().isConflict());
        setBookingTime(earliest);
        mvc.perform(attendanceAction(booking, action, owner)).andExpect(status().isForbidden());
        mvc.perform(attendanceAction(booking, action, "invalid")).andExpect(status().isUnauthorized());
        String disabledAccount = UUID.randomUUID().toString();
        var disabled = new UserAccount(disabledAccount, AccountHolderType.STAFF, UUID.randomUUID().toString(),
                "disabled@example.test", "unused-test-hash", Set.of(UserRole.OFFICE_STAFF));
        disabled.disable();
        when(accounts.findById(disabledAccount)).thenReturn(Optional.of(disabled));
        mvc.perform(attendanceAction(booking, action, tokens.issue(disabledAccount))).andExpect(status().isUnauthorized());
        mvc.perform(attendanceAction(booking, action, office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(action.equals("complete") ? "COMPLETED" : "NO_SHOW"))
                .andExpect(jsonPath("$.lifecycle." + (action.equals("complete") ? "completedAt" : "noShowMarkedAt")).exists())
                .andExpect(jsonPath("$.booking.appointmentNumber").value(booking.getAppointmentNumber()));
        mvc.perform(attendanceAction(stored(booking), action, office)).andExpect(status().isConflict());
        assertThat(reservations.findById(booking.getReservationId()).orElseThrow().getStatus())
                .isEqualTo(ResourceReservationStatus.RESERVED);
        mvc.perform(bearer(get(APPOINTMENTS + "/history"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value(action.equals("complete") ? "COMPLETED" : "NO_SHOW"))
                .andExpect(jsonPath("$[0].booking.appointmentNumber").value(booking.getAppointmentNumber()));
        assertThat(resourceAvailability.isAvailable(new ResourceReference(ROOM, resources.roomId()), slot)).isFalse();
    }

    @Test
    void lifecycleRoutesCheckAuthenticationRolesOwnershipAndPayload() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        String other = patientToken();
        String office = staffToken(UserRole.OFFICE_STAFF);
        var original = confirm(offered(patient, VisitType.LAB, bookingResources(), lifecycleSlot(10, 15)), owner);
        var replacement = offered(patient, VisitType.LAB, bookingResources(), lifecycleSlot(11, 15));
        mvc.perform(post(APPOINTMENTS + "/" + original.getAppointmentId() + "/cancel")).andExpect(status().isUnauthorized());
        mvc.perform(cancelAction(original, office)).andExpect(status().isForbidden());
        expectNotFound(cancelAction(original, other));
        expectNotFound(rescheduleAction(original, replacement, other));
        mvc.perform(patientLifecycleAction(original, "cancel", owner, """
                {"expectedUpdatedAt":"%s","reason":"  "}
                """.formatted(original.getUpdatedAt()))).andExpect(status().isBadRequest());
        mvc.perform(patientLifecycleAction(original, "reschedule", owner, "{}")).andExpect(status().isBadRequest());
        mvc.perform(get(APPOINTMENTS + "/upcoming")).andExpect(status().isUnauthorized());
        mvc.perform(bearer(get(APPOINTMENTS + "/history"), office)).andExpect(status().isForbidden());
        mvc.perform(bearer(post("/api/staff/appointments/missing/complete"), office)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
        mvc.perform(bearer(post("/api/staff/appointments/missing/complete"), office)
                .contentType(MediaType.APPLICATION_JSON).content("{\"expectedUpdatedAt\":\"" + BOOKING_NOW + "\"}"))
                .andExpect(status().isNotFound());
        assertStillBooked(original);
    }

    @Test
    void staffIdentityUsesOneBulkLookupForOnlyTheCurrentPage() throws Exception {
        String patient = UUID.randomUUID().toString();
        String offPage = UUID.randomUUID().toString();
        String missing = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        patientToken(offPage);
        String office = staffToken(UserRole.OFFICE_STAFF);
        String admin = staffToken(UserRole.ADMIN);
        var adapter = new PostgresPatientRepository(patientRows, new PatientMapper());
        when(patients.findAllById(any())).thenAnswer(call -> adapter.findAllById(call.getArgument(0)));
        when(patients.findById(missing)).thenReturn(Optional.empty());
        var time = BOOKING_NOW.plusYears(20);
        var older = monitoredAppointment(offPage, VisitType.LAB, AppointmentStatus.VALIDATED, time, null);
        var unresolved = monitoredAppointment(missing, VisitType.LAB, AppointmentStatus.VALIDATED, time.plusSeconds(1), null);
        var first = monitoredAppointment(patient, VisitType.LAB, AppointmentStatus.VALIDATED, time.plusSeconds(2), null);
        var newest = monitoredAppointment(patient, VisitType.LAB, AppointmentStatus.VALIDATED, time.plusSeconds(3), null);
        String path = "/api/staff/appointments";
        clearInvocations(patients);

        mvc.perform(bearer(get(path).param("size", "3"), office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].appointmentId",
                        contains(newest.getAppointmentId(), first.getAppointmentId(), unresolved.getAppointmentId())))
                .andExpect(jsonPath("$.items[0].patientId").value(patient))
                .andExpect(jsonPath("$.items[0].patientName").value("Synthetic patient"))
                .andExpect(jsonPath("$.items[1].patientName").value("Synthetic patient"))
                .andExpect(jsonPath("$.items[2].patientId").value(missing))
                .andExpect(jsonPath("$.items[2].patientName").doesNotHaveJsonPath());
        verify(patients).findAllById(Set.of(patient, missing));
        org.mockito.Mockito.verifyNoMoreInteractions(patients);
        clearInvocations(patients);

        mvc.perform(bearer(get(path).param("visitType", "LAB").param("status", "VALIDATED")
                .param("size", "3").param("page", "1"), admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.items[0].appointmentId").value(older.getAppointmentId()))
                .andExpect(jsonPath("$.items[0].patientId").value(offPage));
        mvc.perform(bearer(get(path + "/dashboard"), office)).andExpect(status().isOk());
        mvc.perform(bearer(get(path).param("q", UUID.randomUUID().toString()), office))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalItems").value(0));
        verify(patients).findAllById(argThat(ids -> ids.contains(offPage) && !ids.contains(patient) && !ids.contains(missing)));
        org.mockito.Mockito.verifyNoMoreInteractions(patients);

        mvc.perform(bearer(get(path + "/" + newest.getAppointmentId()), admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.patientId").value(patient))
                .andExpect(jsonPath("$.appointment.patientName").value("Synthetic patient"));
        mvc.perform(bearer(get(path + "/" + unresolved.getAppointmentId()), office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.patientId").value(missing))
                .andExpect(jsonPath("$.appointment.patientName").doesNotHaveJsonPath());
        mvc.perform(bearer(get(path), owner)).andExpect(status().isForbidden());
        mvc.perform(bearer(get(APPOINTMENTS), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].appointmentId").value(newest.getAppointmentId()))
                .andExpect(jsonPath("$..patientName").isEmpty())
                .andExpect(jsonPath("$..patientId").isEmpty());
    }

    @Test
    void staffSearchCountsSubmittedAppointmentsAndSortsPreciseTimestamps() throws Exception {
        String office = staffToken(UserRole.OFFICE_STAFF);
        String admin = staffToken(UserRole.ADMIN);
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        String staffPath = "/api/staff/appointments";
        var dashboard = mvc.perform(bearer(get(staffPath + "/dashboard"), office)).andExpect(status().isOk()).andReturn();
        int before = JsonPath.read(dashboard.getResponse().getContentAsString(), "$.total");
        String draft = createDraft(owner);
        String reopened = createDraft(owner);
        mvc.perform(bearer(post(reopened + "/submit"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVALID"));
        mvc.perform(bearer(post(reopened + "/reopen"), owner)).andExpect(status().isOk());

        var tie = BOOKING_NOW.plusWeeks(20).withNano(734);
        var one = monitoredAppointment(patient, VisitType.FOLLOW_UP, AppointmentStatus.VALIDATED, tie, null);
        var two = monitoredAppointment(patient, VisitType.FOLLOW_UP, AppointmentStatus.VALIDATED, tie, null);
        var newest = monitoredAppointment(patient, VisitType.FOLLOW_UP, AppointmentStatus.VALIDATED, tie.plusNanos(1), null);
        var booking = confirm(offered(patient, VisitType.LAB, bookingResources(), lifecycleSlot(10, 15)), owner);
        var tiedIds = List.of(one.getAppointmentId(), two.getAppointmentId()).stream().sorted().toList();

        mvc.perform(bearer(get(staffPath + "/dashboard"), admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(before + 4))
                .andExpect(jsonPath("$.countsByStatus.VALIDATED").exists())
                .andExpect(jsonPath("$.countsByStatus.DRAFT").doesNotHaveJsonPath());
        mvc.perform(bearer(get(staffPath).param("visitType", "FOLLOW_UP").param("status", "VALIDATED")
                .param("size", "2"), office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].appointmentId", contains(newest.getAppointmentId(), tiedIds.getFirst())))
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(2));
        mvc.perform(bearer(get(staffPath).param("visitType", "FOLLOW_UP").param("status", "VALIDATED")
                .param("size", "2").param("page", "1"), office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].appointmentId").value(tiedIds.getLast()));
        for (String search : List.of(booking.getAppointmentId(), booking.getRequestReference(), booking.getAppointmentNumber())) {
            mvc.perform(bearer(get(staffPath).param("q", " " + search + " "), office)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalItems").value(1))
                    .andExpect(jsonPath("$.items[0].booking.appointmentNumber").value(booking.getAppointmentNumber()))
                    .andExpect(jsonPath("$.items[0].booking.slot.facilityName").value("Synthetic booking clinic"));
        }
        mvc.perform(bearer(get(staffPath + "/" + booking.getAppointmentId()), admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.booking.slot.nurseName").value("Synthetic clinician"))
                .andExpect(jsonPath("$.appointment.booking.slot.roomName").value("Synthetic booking room"));
        mvc.perform(bearer(get(staffPath).param("q", booking.getAppointmentNumber()).param("visitType", "PROCEDURE"), office))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalItems").value(0));
        for (String path : List.of(draft, reopened)) {
            String id = appointmentId(path);
            mvc.perform(bearer(get(staffPath).param("q", id), office)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalItems").value(0));
            mvc.perform(bearer(get(staffPath + "/" + id), office)).andExpect(status().isNotFound());
            mvc.perform(bearer(get(staffPath + "/" + id + "/triage"), office)).andExpect(status().isNotFound());
            var hidden = appointments.findById(id).orElseThrow();
            mvc.perform(retryTriage(hidden, office)).andExpect(status().isNotFound());
            mvc.perform(attendanceAction(hidden, "complete", office)).andExpect(status().isNotFound());
            mvc.perform(attendanceAction(hidden, "no-show", office)).andExpect(status().isNotFound());
        }
        assertThat(stored(newest).snapshot()).isEqualTo(newest.snapshot());
    }

    @ParameterizedTest
    @CsvSource({"page,-1", "page,text", "page,2147483647", "size,0", "size,101",
            "status,NOT_A_STATUS", "visitType,NOT_A_VISIT"})
    void staffSearchRejectsInvalidParameters(String parameter, String value) throws Exception {
        mvc.perform(bearer(get("/api/staff/appointments").param(parameter, value), staffToken(UserRole.OFFICE_STAFF)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void staffDashboardRoutesEnforceJwtCurrentRolesAndActiveHolders() throws Exception {
        String office = staffToken(UserRole.OFFICE_STAFF);
        String admin = staffToken(UserRole.ADMIN);
        String patient = patientToken();
        String disabledId = UUID.randomUUID().toString();
        var disabledAccount = new UserAccount(disabledId, AccountHolderType.STAFF, UUID.randomUUID().toString(),
                "disabled@example.test", "unused-test-hash", Set.of(UserRole.OFFICE_STAFF));
        disabledAccount.disable();
        when(accounts.findById(disabledId)).thenReturn(Optional.of(disabledAccount));
        String disabledToken = tokens.issue(disabledId);
        String holderId = UUID.randomUUID().toString();
        var deactivatedStaff = new Staff(holderId, "Inactive staff", "staff@example.test", StaffType.OFFICE_STAFF);
        deactivatedStaff.deactivate();
        when(staff.findById(holderId)).thenReturn(Optional.of(deactivatedStaff));
        String inactiveHolderToken = tokenFor(holderId, AccountHolderType.STAFF, UserRole.OFFICE_STAFF);
        var target = monitoredAppointment(UUID.randomUUID().toString(), VisitType.LAB, AppointmentStatus.VALIDATED,
                BOOKING_NOW, null);
        String path = "/api/staff/appointments";
        for (String route : List.of(path, path + "/dashboard", path + "/" + target.getAppointmentId(),
                path + "/" + target.getAppointmentId() + "/triage")) {
            mvc.perform(get(route)).andExpect(status().isUnauthorized());
            mvc.perform(bearer(get(route), "invalid")).andExpect(status().isUnauthorized());
            mvc.perform(bearer(get(route), disabledToken)).andExpect(status().isUnauthorized());
            mvc.perform(bearer(get(route), inactiveHolderToken)).andExpect(status().isUnauthorized());
            mvc.perform(bearer(get(route), patient)).andExpect(status().isForbidden());
            mvc.perform(bearer(get(route), office)).andExpect(status().isOk());
            mvc.perform(bearer(get(route), admin)).andExpect(status().isOk());
        }
        mvc.perform(post(path + "/" + target.getAppointmentId() + "/triage/retry")).andExpect(status().isUnauthorized());
        for (String invalid : List.of("invalid", disabledToken, inactiveHolderToken)) {
            mvc.perform(retryTriage(target, invalid)).andExpect(status().isUnauthorized());
        }
        mvc.perform(retryTriage(target, patient)).andExpect(status().isForbidden());
        mvc.perform(retryTriage(target, office)).andExpect(status().isConflict());
        mvc.perform(retryTriage(target, admin)).andExpect(status().isConflict());
        assertThat(stored(target).snapshot()).isEqualTo(target.snapshot());
        verifyNoInteractions(engine);
    }

    @Test
    void staffReadsTriageAndPatientRequestListRemainsOwnerOnly() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        String staff = staffToken(UserRole.OFFICE_STAFF);
        var tie = LocalDateTime.now().minusDays(1);
        var pending = monitoredAppointment(patient, VisitType.FOLLOW_UP, AppointmentStatus.TRIAGE_PENDING,
                tie, new TriageConsent(true, true));
        var before = pendingAssessment(pending);
        var complete = monitoredAppointment(patient, VisitType.CONSULTATION, AppointmentStatus.AWAITING_PROPOSAL,
                tie, new TriageConsent(true, true));
        var ended = TriageAssessment.start(UUID.randomUUID().toString(), complete.getAppointmentId(), Instant.now())
                .complete(new TriageResult(new UrgencyScore(0)), Instant.now());
        assessments.save(ended);
        String draft = createDraft(owner);
        String otherOwner = patientToken();
        mvc.perform(bearer(get(APPOINTMENTS), otherOwner)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        createDraft(otherOwner);

        var ties = List.of(pending.getAppointmentId(), complete.getAppointmentId()).stream().sorted().toList();
        mvc.perform(bearer(get(APPOINTMENTS), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].appointmentId", contains(appointmentId(draft), ties.getFirst(), ties.getLast())))
                .andExpect(jsonPath("$[0].status").value("DRAFT"))
                .andExpect(jsonPath("$[0].visitType").value(nullValue()))
                .andExpect(jsonPath("$[0].requestReference").value(nullValue()))
                .andExpect(jsonPath("$..urgencyScore").isEmpty()).andExpect(jsonPath("$..urgencyBand").isEmpty())
                .andExpect(jsonPath("$..auditHistory").isEmpty());
        mvc.perform(get(APPOINTMENTS)).andExpect(status().isUnauthorized());
        mvc.perform(bearer(get(APPOINTMENTS), staff)).andExpect(status().isForbidden());
        mvc.perform(bearer(get(staffTriagePath(pending)), staff)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assessmentId").value(before.getAssessmentId()))
                .andExpect(jsonPath("$[0].status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$[0].urgencyScore").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].auditHistory[*].event", contains("STARTED", "MARKED_PENDING_REVIEW")))
                .andExpect(jsonPath("$[0].auditHistory[1].reasonCode").value("ASSESSMENT_UNAVAILABLE"));
        mvc.perform(bearer(get(staffTriagePath(complete)), staff)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("COMPLETED")).andExpect(jsonPath("$[0].urgencyScore").value(0))
                .andExpect(jsonPath("$[0].urgencyBand").value("ROUTINE"));
        assertThat(assessments.findById(before.getAssessmentId()).orElseThrow().getAuditHistory())
                .isEqualTo(before.getAuditHistory());
        assertThat(stored(complete).snapshot()).isEqualTo(complete.snapshot());
    }

    @ParameterizedTest
    @CsvSource({"-1,TRIAGE_PENDING,MARKED_PENDING_REVIEW", "0,AWAITING_PATIENT_RESPONSE,COMPLETED",
            "81,REFERRED_TO_CLINICAL_STAFF,COMPLETED"})
    void staffRetryKeepsAssessmentAndUsesExistingRouting(int score, String appointmentStatus, String auditEvent) throws Exception {
        String patient = UUID.randomUUID().toString();
        patientToken(patient);
        var pending = monitoredAppointment(patient, VisitType.CONSULTATION,
                AppointmentStatus.TRIAGE_PENDING, LocalDateTime.now().minusDays(1), new TriageConsent(true, true));
        var before = pendingAssessment(pending);
        String office = staffToken(score == 81 ? UserRole.ADMIN : UserRole.OFFICE_STAFF);
        if (score == -1) {
            doThrow(new TriageEngineUnavailableException("Synthetic outage")).when(engine).score(any());
        } else {
            doReturn(score).when(engine).score(any());
        }
        if (score == 0) {
            when(slots.generate(eq(VisitType.CONSULTATION), any(), any(), any(), any(), eq(1)))
                    .thenReturn(List.of(proposalFor("staff-retry-doctor")));
        }
        mvc.perform(retryTriage(pending, office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.appointment.appointment.status").value(appointmentStatus))
                .andExpect(jsonPath("$.appointment.appointment.patientId").value(patient))
                .andExpect(jsonPath("$.appointment.appointment.patientName").value("Synthetic patient"))
                .andExpect(jsonPath("$.assessments[0].assessmentId").value(before.getAssessmentId()))
                .andExpect(jsonPath("$.assessments[0].auditHistory[*].event",
                        contains("STARTED", "MARKED_PENDING_REVIEW", "RETRIED", auditEvent)));
        mvc.perform(retryTriage(pending, office)).andExpect(status().isConflict());
        verify(engine, times(1)).score(any());
        assertThat(assessments.findByAppointmentId(pending.getAppointmentId())).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void staffRetryReportsHistoricalClinicalErrorsWithoutChangingPendingRecords(boolean missingContext) throws Exception {
        String patient = UUID.randomUUID().toString();
        patientToken(patient);
        ClinicalContext clinical = missingContext ? null
                : new ClinicalContext(35, null, null, true, List.of("\u00a0"), null);
        var pending = monitoredAppointment(patient, VisitType.FOLLOW_UP, AppointmentStatus.TRIAGE_PENDING,
                LocalDateTime.now().minusDays(1), new TriageConsent(true, true), clinical);
        var before = pendingAssessment(pending);
        String field = missingContext ? "clinicalContext" : "currentMedications";

        mvc.perform(retryTriage(pending, staffToken(UserRole.OFFICE_STAFF)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field", contains(field)))
                .andExpect(jsonPath("$.message").isNotEmpty());

        verifyNoInteractions(engine, slots);
        assertThat(stored(pending).snapshot()).isEqualTo(pending.snapshot());
        var after = assessments.findById(before.getAssessmentId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(TriageAssessmentStatus.PENDING_REVIEW);
        assertThat(after.getAuditHistory()).isEqualTo(before.getAuditHistory());
    }

    @ParameterizedTest
    @ValueSource(strings = {"planned", "unanswered", "declined", "wrong-status", "no-assessment", "completed-assessment"})
    void staffRetryRejectsIneligibleRequestsBeforeScoring(String condition) throws Exception {
        var pending = monitoredAppointment(UUID.randomUUID().toString(),
                condition.equals("planned") ? VisitType.LAB : VisitType.CONSULTATION,
                condition.equals("wrong-status") ? AppointmentStatus.VALIDATED : AppointmentStatus.TRIAGE_PENDING,
                LocalDateTime.now().minusDays(1), switch (condition) {
                    case "unanswered" -> null;
                    case "declined" -> new TriageConsent(false, true);
                    default -> new TriageConsent(true, true);
                });
        if (condition.equals("completed-assessment")) {
            var now = Instant.now();
            assessments.save(TriageAssessment.start(UUID.randomUUID().toString(), pending.getAppointmentId(), now)
                    .complete(new TriageResult(new UrgencyScore(1)), now));
        } else if (!condition.equals("no-assessment")) {
            pendingAssessment(pending);
        }
        mvc.perform(retryTriage(pending, staffToken(UserRole.OFFICE_STAFF))).andExpect(status().isConflict());
        assertThat(stored(pending).snapshot()).isEqualTo(pending.snapshot());
        verifyNoInteractions(engine);
    }

    @Test
    void concurrentStaffRetriesUseOneEngineAttemptEvenWhenTheFirstRemainsPending() throws Exception {
        var pending = monitoredAppointment(UUID.randomUUID().toString(), VisitType.CONSULTATION,
                AppointmentStatus.TRIAGE_PENDING, LocalDateTime.now().minusDays(1), new TriageConsent(true, true));
        var before = pendingAssessment(pending);
        String office = staffToken(UserRole.OFFICE_STAFF);
        String admin = staffToken(UserRole.ADMIN);
        doThrow(new TriageEngineUnavailableException("Synthetic outage")).when(engine).score(any());
        var beforeLocks = new CyclicBarrier(2);
        doAnswer(invocation -> {
            beforeLocks.await(10, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        }).when(AopTestUtils.<BookingLocks>getUltimateTargetObject(bookingLocks)).acquire(any(), eq(List.of()));
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> mvc.perform(retryTriage(pending, office)).andReturn().getResponse().getStatus());
            var second = executor.submit(() -> mvc.perform(retryTriage(pending, admin)).andReturn().getResponse().getStatus());
            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 409);
        }
        verify(engine, times(1)).score(any());
        assertThat(assessments.findById(before.getAssessmentId()).orElseThrow().getAuditHistory()).hasSize(4);
        assertThat(stored(pending).getStatus()).isEqualTo(AppointmentStatus.TRIAGE_PENDING);
    }

    @Test
    void staffRetryRollsBackOnUnexpectedEngineAndDatabaseFailures() throws Exception {
        var pending = monitoredAppointment(UUID.randomUUID().toString(), VisitType.CONSULTATION,
                AppointmentStatus.TRIAGE_PENDING, LocalDateTime.now().minusDays(1), new TriageConsent(true, true));
        var before = pendingAssessment(pending);
        String office = staffToken(UserRole.OFFICE_STAFF);
        doThrow(new IllegalStateException("Unexpected scoring error")).when(engine).score(any());
        assertThatThrownBy(() -> mvc.perform(retryTriage(pending, office)))
                .hasRootCauseInstanceOf(IllegalStateException.class).hasStackTraceContaining("Unexpected scoring error");
        assertThat(stored(pending).snapshot()).isEqualTo(pending.snapshot());
        assertThat(assessments.findById(before.getAssessmentId()).orElseThrow().getAuditHistory())
                .isEqualTo(before.getAuditHistory());

        doReturn(0).when(engine).score(any());
        var transaction = new TransactionTemplate(transactionManager);
        assertThatThrownBy(() -> transaction.executeWithoutResult(ignored -> {
            entityManager.createNativeQuery("""
                    alter table {h-schema}appointments add constraint reject_retry_appointment
                    check (status <> 'AWAITING_PROPOSAL') not valid
                    """).executeUpdate();
            try {
                mvc.perform(retryTriage(pending, office)).andExpect(status().isOk());
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
        })).hasStackTraceContaining("reject_retry_appointment");
        assertThat(stored(pending).snapshot()).isEqualTo(pending.snapshot());
        assertThat(assessments.findById(before.getAssessmentId()).orElseThrow().getAuditHistory())
                .isEqualTo(before.getAuditHistory());
    }

    private Appointment monitoredAppointment(String patient, VisitType type, AppointmentStatus status, LocalDateTime updatedAt,
                                             TriageConsent consent) {
        ClinicalContext clinical = status == AppointmentStatus.TRIAGE_PENDING && type.usesMlTriage()
                ? new ClinicalContext(35, null, null, false, null, null) : null;
        return monitoredAppointment(patient, type, status, updatedAt, consent, clinical);
    }

    private Appointment monitoredAppointment(String patient, VisitType type, AppointmentStatus status, LocalDateTime updatedAt,
                                             TriageConsent consent, ClinicalContext clinical) {
        String id = UUID.randomUUID().toString();
        LocalDateTime submittedAt = updatedAt.minusHours(1);
        var appointment = Appointment.restore(new AppointmentState(
                id, patient, "REQ-" + id, null, status, new AppointmentIntake(type, "Synthetic request", null, null),
                clinical, null, null, consent, null, submittedAt, updatedAt, submittedAt, null, List.of(),
                null, null, null, null, null, null, null, null));
        appointments.save(appointment);
        return appointment;
    }

    private TriageAssessment pendingAssessment(Appointment appointment) {
        var now = Instant.now().minusSeconds(5);
        var assessment = TriageAssessment.start(UUID.randomUUID().toString(), appointment.getAppointmentId(), now)
                .markPendingReview(TriageReasonCode.ASSESSMENT_UNAVAILABLE, now);
        assessments.save(assessment);
        return assessment;
    }

    private static String staffTriagePath(Appointment appointment) {
        return "/api/staff/appointments/" + appointment.getAppointmentId() + "/triage";
    }

    private static MockHttpServletRequestBuilder retryTriage(Appointment appointment, String token) {
        return bearer(post(staffTriagePath(appointment) + "/retry"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"expectedUpdatedAt\":\"" + appointment.getUpdatedAt() + "\"}");
    }

    @Test
    void deletesOnlyTheOwnedDraftAndItsCollectionsUsingTheExactRevision() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        String other = patientToken();
        String office = staffToken(UserRole.OFFICE_STAFF);
        String id = UUID.randomUUID().toString();
        var revision = BOOKING_NOW.withNano(123456789);
        var draft = Appointment.createDraft(id, patient, revision);
        draft.updateDraft(null, new com.patientportal.domain.appointment.model.ClinicalContext(
                null, null, List.of("Synthetic condition"), null, List.of("Synthetic medication"), List.of("Synthetic allergy")),
                null, null, null, revision);
        appointments.save(draft);
        String path = APPOINTMENTS + "/" + id;
        String retained = createDraft(owner);
        assertThat(chronicConditionRows(id)).isEqualTo(1);

        mvc.perform(bearer(get(path), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.canDeleteDraft").value(true));
        mvc.perform(delete(path).param("expectedUpdatedAt", revision.toString())).andExpect(status().isUnauthorized());
        mvc.perform(draftDeletion(path, "invalid", revision)).andExpect(status().isUnauthorized());
        mvc.perform(draftDeletion(path, office, revision)).andExpect(status().isForbidden());
        expectNotFound(draftDeletion(path, other, revision));
        mvc.perform(bearer(delete(path), owner)).andExpect(status().isBadRequest());
        mvc.perform(bearer(delete(path).param("expectedUpdatedAt", "invalid"), owner)).andExpect(status().isBadRequest());
        mvc.perform(draftDeletion(path, owner, revision.minusNanos(1))).andExpect(status().isConflict());
        mvc.perform(draftDeletion(path, owner, revision)).andExpect(status().isNoContent());

        expectNotFound(draftDeletion(path, owner, revision));
        expectNotFound(bearer(get(path), owner));
        mvc.perform(bearer(get(APPOINTMENTS), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].appointmentId", contains(appointmentId(retained))))
                .andExpect(jsonPath("$[0].canDeleteDraft").value(true));
        assertThat(chronicConditionRows(id)).isZero();
    }

    @Test
    void submittedHistoryRemainsProtectedAfterReopeningToDraft() throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVALID"))
                .andExpect(jsonPath("$.canDeleteDraft").value(false));
        var submitted = appointments.findById(appointmentId(path)).orElseThrow();
        mvc.perform(draftDeletion(path, owner, submitted.getUpdatedAt())).andExpect(status().isConflict());
        mvc.perform(bearer(post(path + "/reopen"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.canDeleteDraft").value(false));
        var reopened = stored(submitted);
        mvc.perform(draftDeletion(path, owner, reopened.getUpdatedAt())).andExpect(status().isConflict());
        mvc.perform(bearer(get(APPOINTMENTS), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requestReference").value(submitted.getRequestReference()))
                .andExpect(jsonPath("$[0].canDeleteDraft").value(false));
        assertThat(stored(submitted).getSubmittedAt()).isEqualTo(submitted.getSubmittedAt());
    }

    @Test
    void databaseRejectionRollsBackDraftAndCollectionRemoval() throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        String id = appointmentId(path);
        mvc.perform(draftUpdate(path, owner, """
                {"clinicalContext":{"chronicConditions":["Synthetic condition"]}}
                """)).andExpect(status().isOk());
        var before = appointments.findById(id).orElseThrow();
        var transaction = new TransactionTemplate(transactionManager);
        assertThatThrownBy(() -> transaction.executeWithoutResult(ignored -> {
            entityManager.createNativeQuery("""
                    create table {h-schema}test_draft_delete_hold (
                        id varchar(255) constraint test_draft_delete_fk references {h-schema}appointments(appointment_id)
                    )
                    """).executeUpdate();
            entityManager.createNativeQuery("insert into {h-schema}test_draft_delete_hold (id) values (:id)")
                    .setParameter("id", id).executeUpdate();
            try {
                mvc.perform(draftDeletion(path, owner, before.getUpdatedAt())).andExpect(status().isNoContent());
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        })).isInstanceOf(DataIntegrityViolationException.class).hasStackTraceContaining("test_draft_delete_fk");
        assertThat(stored(before).snapshot()).isEqualTo(before.snapshot());
        assertThat(chronicConditionRows(id)).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"delete,true", "edit,true", "edit,false", "submit,true", "submit,false"})
    void concurrentDraftChangesCannotEraseHistoryOrRecreateDeletedRequests(String competingAction, boolean deleteWins)
            throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        String id = appointmentId(path);
        mvc.perform(draftUpdate(path, owner, validDraft())).andExpect(status().isOk());
        var draft = appointments.findById(id).orElseThrow();
        var beforeWrite = new CyclicBarrier(2);
        var winnerFinished = new CountDownLatch(1);
        var adapter = AopTestUtils.<AppointmentRepository>getUltimateTargetObject(appointments);
        doAnswer(invocation -> {
            beforeWrite.await(10, TimeUnit.SECONDS);
            if (!deleteWins) assertThat(winnerFinished.await(10, TimeUnit.SECONDS)).isTrue();
            return invocation.callRealMethod();
        }).when(adapter).deleteDraft(argThat(appointment -> appointment.getAppointmentId().equals(id)));
        if (!competingAction.equals("delete")) {
            doAnswer(invocation -> {
                beforeWrite.await(10, TimeUnit.SECONDS);
                if (deleteWins) assertThat(winnerFinished.await(10, TimeUnit.SECONDS)).isTrue();
                return invocation.callRealMethod();
            }).when(adapter).save(argThat(appointment -> appointment.getAppointmentId().equals(id)));
        }

        var otherRequest = switch (competingAction) {
            case "edit" -> draftUpdate(path, owner, "{\"intake\":{\"reasonForVisit\":\"Concurrent edit\"}}");
            case "submit" -> bearer(post(path + "/submit"), owner);
            default -> draftDeletion(path, owner, draft.getUpdatedAt());
        };
        try (var executor = Executors.newFixedThreadPool(2)) {
            var deleting = executor.submit(() -> {
                try {
                    return mvc.perform(draftDeletion(path, owner, draft.getUpdatedAt())).andReturn().getResponse().getStatus();
                } finally {
                    if (deleteWins) winnerFinished.countDown();
                }
            });
            var other = executor.submit(() -> {
                try {
                    return mvc.perform(otherRequest).andReturn().getResponse().getStatus();
                } finally {
                    if (!deleteWins) winnerFinished.countDown();
                }
            });
            int deleteStatus = deleting.get(15, TimeUnit.SECONDS);
            int otherStatus = other.get(15, TimeUnit.SECONDS);
            if (competingAction.equals("delete")) {
                assertThat(List.of(deleteStatus, otherStatus)).containsExactlyInAnyOrder(204, 409);
            } else {
                assertThat(deleteStatus).isEqualTo(deleteWins ? 204 : 409);
                assertThat(otherStatus).isEqualTo(deleteWins ? 409 : 200);
            }
        }
        if (deleteWins) {
            assertThat(appointments.findById(id)).isEmpty();
            assertThat(assessments.findByAppointmentId(id)).isEmpty();
        } else if (competingAction.equals("submit")) {
            assertThat(stored(draft).getSubmittedAt()).isNotNull();
            assertThat(assessments.findByAppointmentId(id)).hasSize(1);
        } else {
            assertThat(stored(draft).getIntake().reasonForVisit()).isEqualTo("Concurrent edit");
        }
        assertThat(chronicConditionRows(id)).isZero();
    }

    private long chronicConditionRows(String id) {
        return new TransactionTemplate(transactionManager).execute(ignored ->
                ((Number) entityManager.createNativeQuery("""
                        select count(*) from {h-schema}appointment_chronic_conditions where appointment_id = :id
                        """).setParameter("id", id).getSingleResult()).longValue());
    }

    private static MockHttpServletRequestBuilder draftDeletion(String path, String token, LocalDateTime revision) {
        return bearer(delete(path).param("expectedUpdatedAt", revision.toString()), token);
    }

    private Appointment confirm(Appointment appointment, String owner) throws Exception {
        mvc.perform(proposalAction(appointment, "accept", owner)).andExpect(status().isOk());
        return stored(appointment);
    }

    @Test
    void schedulerUsesTheCurrentSettingAndExactClinicDateForThreeVisitTypes() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        LocalDate bookedDate = BOOKING_DAY.plusWeeks(4);
        var consultation = confirm(offered(patient, VisitType.CONSULTATION, resources,
                reminderSlot(bookedDate, 9, VisitType.CONSULTATION)), owner);
        var lab = confirm(offered(patient, VisitType.LAB, resources, reminderSlot(bookedDate, 10, VisitType.LAB)), owner);
        var immunization = confirm(offered(patient, VisitType.IMMUNIZATION, resources,
                reminderSlot(bookedDate, 11, VisitType.IMMUNIZATION)), owner);
        var missed = confirm(offered(patient, VisitType.LAB, resources,
                reminderSlot(bookedDate.minusWeeks(1), 12, VisitType.LAB)), owner);
        var lateProposal = offered(patient, VisitType.LAB, resources, reminderSlot(bookedDate, 13, VisitType.LAB));
        var pending = offered(patient, VisitType.LAB, resources, reminderSlot(bookedDate, 14, VisitType.LAB));

        reminderSettings.save(new ReminderSettings(2));
        setBookingTime(bookedDate.minusDays(3).atStartOfDay());
        reminderJob.generateDueReminders();
        assertThat(reminderSources(patient)).isEmpty();
        reminderSettings.save(new ReminderSettings(3));
        setBookingTime(bookedDate.minusDays(3).atStartOfDay().minusNanos(1));
        reminderJob.generateDueReminders();
        assertThat(reminderSources(patient)).isEmpty();

        setBookingTime(bookedDate.minusDays(3).atStartOfDay());
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(reminderJob::generateDueReminders);
            var second = executor.submit(reminderJob::generateDueReminders);
            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);
        }
        reminderJob.generateDueReminders();
        assertThat(reminderSources(patient)).containsExactlyInAnyOrder(consultation.getAppointmentId(),
                lab.getAppointmentId(), immunization.getAppointmentId());

        setBookingTime(bookedDate.minusDays(2).atTime(8, 0));
        var lateBooking = confirm(lateProposal, owner);
        reminderJob.generateDueReminders();
        assertThat(reminderSources(patient)).doesNotContain(missed.getAppointmentId(), lateBooking.getAppointmentId(),
                pending.getAppointmentId());
    }

    @Test
    void schedulerRechecksWhenCancellationCommitsWhileItWaitsForTheBookingLock() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        LocalDate bookedDate = BOOKING_DAY.plusWeeks(5);
        var booking = confirm(offered(patient, VisitType.LAB, bookingResources(),
                reminderSlot(bookedDate, 10, VisitType.LAB)), owner);
        reminderSettings.save(new ReminderSettings(2));
        setBookingTime(bookedDate.minusDays(2).atTime(8, 0));
        var candidateFound = new CountDownLatch(1);
        var cancellationFinished = new CountDownLatch(1);
        doAnswer(invocation -> {
            candidateFound.countDown();
            assertThat(cancellationFinished.await(10, TimeUnit.SECONDS)).isTrue();
            return invocation.callRealMethod();
        }).when(AopTestUtils.<BookingLocks>getUltimateTargetObject(bookingLocks)).acquire(eq(patient), eq(List.of()));

        try (var executor = Executors.newSingleThreadExecutor()) {
            var job = executor.submit(reminderJob::generateDueReminders);
            try {
                assertThat(candidateFound.await(10, TimeUnit.SECONDS)).isTrue();
                mvc.perform(cancelAction(booking, owner)).andExpect(status().isOk());
            } finally {
                cancellationFinished.countDown();
            }
            job.get(15, TimeUnit.SECONDS);
        }
        assertThat(reminderSources(patient)).isEmpty();
        assertThat(notifications.findByPatientId(patient, 0, 10).items())
                .extracting(com.patientportal.domain.notification.model.Notification::type)
                .containsExactlyInAnyOrder(Type.APPOINTMENT_CONFIRMED, Type.APPOINTMENT_CANCELLED);
    }

    @Test
    void rescheduleCreatesOneChangeAlertAndOnlyTheReplacementGetsAReminder() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        LocalDate originalDate = BOOKING_DAY.plusWeeks(6);
        LocalDate replacementDate = originalDate.plusWeeks(1);
        var original = confirm(offered(patient, VisitType.LAB, resources, reminderSlot(originalDate, 10, VisitType.LAB)),
                owner);
        var replacement = offered(patient, VisitType.LAB, resources, reminderSlot(replacementDate, 11, VisitType.LAB));
        setBookingTime(BOOKING_NOW.plusSeconds(1));
        mvc.perform(rescheduleAction(original, replacement, owner)).andExpect(status().isOk());
        var entries = notifications.findByPatientId(patient, 0, 10).items();
        assertThat(entries).extracting(com.patientportal.domain.notification.model.Notification::type)
                .containsExactly(Type.APPOINTMENT_RESCHEDULED, Type.APPOINTMENT_CONFIRMED);
        assertThat(entries.getFirst().sourceId()).isEqualTo(original.getAppointmentId());
        assertThat(entries.getFirst().replacementAppointmentId()).isEqualTo(replacement.getAppointmentId());
        assertThat(entries.getFirst().bookedStart()).isEqualTo(replacement.getProposal().timeSlot().startTime());

        reminderSettings.save(new ReminderSettings(2));
        setBookingTime(originalDate.minusDays(2).atTime(8, 0));
        reminderJob.generateDueReminders();
        assertThat(reminderSources(patient)).isEmpty();
        setBookingTime(replacementDate.minusDays(2).atTime(8, 0));
        reminderJob.generateDueReminders();
        assertThat(reminderSources(patient)).containsExactly(replacement.getAppointmentId());
    }

    @Test
    void notificationWriteFailureRollsBackConfirmationAndReservation() throws Exception {
        String patient = UUID.randomUUID().toString();
        String owner = patientToken(patient);
        var resources = bookingResources();
        var proposed = offered(patient, VisitType.LAB, resources, bookingSlot(10, 15));
        var transaction = new TransactionTemplate(transactionManager);
        assertThatThrownBy(() -> transaction.executeWithoutResult(ignored -> {
            entityManager.createNativeQuery("""
                    alter table {h-schema}notifications add constraint reject_confirmation_alert
                    check (notification_type <> 'APPOINTMENT_CONFIRMED') not valid
                    """).executeUpdate();
            try {
                mvc.perform(proposalAction(proposed, "accept", owner));
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
        })).hasStackTraceContaining("reject_confirmation_alert");
        assertThat(stored(proposed).snapshot()).isEqualTo(proposed.snapshot());
        assertThat(reservations.findActiveByResource(new ResourceReference(ROOM, resources.roomId()))).isEmpty();
        assertThat(notifications.findByPatientId(patient, 0, 10).items()).isEmpty();
    }

    private List<String> reminderSources(String patient) {
        return notifications.findByPatientId(patient, 0, 100).items().stream()
                .filter(notification -> notification.type() == Type.APPOINTMENT_REMINDER)
                .map(com.patientportal.domain.notification.model.Notification::sourceId).toList();
    }

    private static TimeSlot reminderSlot(LocalDate day, int hour, VisitType type) {
        LocalDateTime start = day.atTime(hour, 0);
        return new TimeSlot(start, start.plus(new VisitSchedulingPolicy().forVisitType(type).duration()));
    }

    private Appointment stored(Appointment appointment) {
        return appointments.findById(appointment.getAppointmentId()).orElseThrow();
    }

    private void assertStillBooked(Appointment original) {
        assertThat(original.getStatus()).isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(stored(original).snapshot()).isEqualTo(original.snapshot());
        assertThat(reservations.findById(original.getReservationId()).orElseThrow().getStatus())
                .isEqualTo(ResourceReservationStatus.RESERVED);
    }

    private void assertReleased(Appointment original, LocalDateTime now) {
        var reservation = reservations.findById(original.getReservationId()).orElseThrow();
        assertThat(reservation.getStatus()).isEqualTo(ResourceReservationStatus.RELEASED);
        assertThat(reservation.getTimeSlot()).isEqualTo(original.getProposal().timeSlot());
        assertThat(reservation.getReleasedAt()).contains(now);
    }

    private void setBookingTime(LocalDateTime now) {
        bookingTime.set(now.toInstant(ZoneOffset.UTC));
    }

    private static LocalDateTime revision(Appointment appointment, boolean stale) {
        return stale ? appointment.getUpdatedAt().minusSeconds(1) : appointment.getUpdatedAt();
    }

    private static TimeSlot lifecycleSlot(int hour, int minutes) {
        var start = BOOKING_DAY.plusWeeks(1).atTime(hour, 0);
        return new TimeSlot(start, start.plusMinutes(minutes));
    }

    private String staffToken(UserRole role) {
        String id = UUID.randomUUID().toString();
        when(staff.findById(id)).thenReturn(Optional.of(
                new Staff(id, "Synthetic staff", "staff@example.test", StaffType.OFFICE_STAFF)));
        return tokenFor(id, AccountHolderType.STAFF, role);
    }

    private static MockHttpServletRequestBuilder cancelAction(Appointment appointment, String owner) {
        return patientLifecycleAction(appointment, "cancel", owner, """
                {"expectedUpdatedAt":"%s","reason":"Plans changed"}
                """.formatted(appointment.getUpdatedAt()));
    }

    private static MockHttpServletRequestBuilder rescheduleAction(Appointment original, Appointment replacement, String owner) {
        return patientLifecycleAction(original, "reschedule", owner, """
                {"expectedUpdatedAt":"%s","replacementAppointmentId":"%s","replacementExpectedUpdatedAt":"%s"}
                """.formatted(original.getUpdatedAt(), replacement.getAppointmentId(), replacement.getUpdatedAt()));
    }

    private static MockHttpServletRequestBuilder patientLifecycleAction(
            Appointment appointment, String action, String owner, String body) {
        return bearer(post(APPOINTMENTS + "/" + appointment.getAppointmentId() + "/" + action), owner)
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static MockHttpServletRequestBuilder attendanceAction(Appointment appointment, String action, String office) {
        return bearer(post("/api/staff/appointments/" + appointment.getAppointmentId() + "/" + action), office)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"expectedUpdatedAt\":\"" + appointment.getUpdatedAt() + "\"}");
    }

    private BookingResources bookingResources() {
        Facility facility = Facility.create(UUID.randomUUID().toString(), "Synthetic booking clinic");
        facilities.save(facility);
        schedules.save(WorkingSchedule.forFacility(facility, workingHours()));
        return bookingResources(facility);
    }

    private BookingResources bookingResources(Facility facility) {
        Room room = Room.create(UUID.randomUUID().toString(), "Synthetic booking room", facility);
        rooms.save(room);
        schedules.save(WorkingSchedule.forRoom(room, workingHours()));
        Staff doctor = bookingClinician(StaffType.DOCTOR);
        Staff nurse = bookingClinician(StaffType.NURSE);
        return new BookingResources(facility.getFacilityId(), room.getRoomId(), doctor.getStaffId(), nurse.getStaffId());
    }

    private Staff bookingClinician(StaffType type) {
        String id = UUID.randomUUID().toString();
        Staff clinician = new Staff(id, "Synthetic clinician", id + "@example.test", type);
        when(staff.findById(id)).thenReturn(Optional.of(clinician));
        schedules.save(WorkingSchedule.forStaff(clinician, workingHours()));
        return clinician;
    }

    private static List<WorkingPeriod> workingHours() {
        return List.of(new WorkingPeriod(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0)));
    }

    private Appointment offered(String patient, VisitType type, BookingResources resources, TimeSlot slot) {
        String id = UUID.randomUUID().toString();
        var rule = new VisitSchedulingPolicy().forVisitType(type);
        var proposal = new AppointmentProposal(slot,
                rule.resourceRequirements().requires(DOCTOR) ? resources.doctorId() : null,
                rule.resourceRequirements().requires(NURSE) ? resources.nurseId() : null,
                resources.roomId(), resources.facilityId());
        LocalDateTime offeredAt = BOOKING_NOW.minusHours(1);
        Appointment appointment = Appointment.restore(new AppointmentState(
                id, patient, "REQ-" + id, null, AppointmentStatus.AWAITING_PATIENT_RESPONSE,
                new AppointmentIntake(type, "Synthetic visit", null, null), null,
                new AppointmentPreferences(null, resources.facilityId(),
                        BOOKING_DAY, slot.startTime().toLocalTime(), slot.endTime().toLocalTime()),
                null, new TriageConsent(true, true), proposal, offeredAt, offeredAt, offeredAt, null, List.of(),
                null, null, null, null, null, null, null, null));
        appointments.save(appointment);
        return appointment;
    }

    private static TimeSlot bookingSlot(int hour, int minutes) {
        LocalDateTime start = BOOKING_DAY.atTime(hour, 0);
        return new TimeSlot(start, start.plusMinutes(minutes));
    }

    private static MockHttpServletRequestBuilder proposalAction(Appointment appointment, String action, String owner) {
        return bearer(post(APPOINTMENTS + "/" + appointment.getAppointmentId() + "/proposal/" + action), owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"expectedUpdatedAt\":\"" + appointment.getUpdatedAt() + "\"}");
    }

    private record BookingResources(String facilityId, String roomId, String doctorId, String nurseId) {
    }

    @Test
    void hidesOtherPatientsRequestsAcrossEveryItemRoute() throws Exception {
        String owner = patientToken();
        String other = patientToken();
        String path = createDraft(owner);
        String id = path.substring(path.lastIndexOf('/') + 1);
        var original = appointments.findById(id).orElseThrow().snapshot();

        expectNotFound(bearer(get(APPOINTMENTS + "/" + UUID.randomUUID()), other));
        expectNotFound(bearer(get(path), other));
        expectNotFound(draftUpdate(path, other, "{}"));
        expectNotFound(bearer(post(path + "/submit"), other));
        expectNotFound(bearer(post(path + "/reopen"), other));

        assertThat(appointments.findById(id).orElseThrow().snapshot()).isEqualTo(original);
        verifyNoInteractions(engine, assessments, slots);
    }

    private static String appointmentId(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{",
            "{\"intake\":{\"visitType\":\"UNKNOWN\"}}",
            "{\"clinicalContext\":{\"age\":-1}}",
            "{\"clinicalContext\":{\"allergies\":[null]}}",
            "{\"resourceRequirements\":{\"requiredResources\":[null]}}",
            "{\"preferences\":{\"preferredStartTime\":\"11:00\",\"preferredEndTime\":\"10:00\"}}"
    })
    void rejectsMalformedAndStructurallyInvalidDrafts(String json) throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        mvc.perform(draftUpdate(path, owner, json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mvc.perform(bearer(get(path), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clinicalContext").value(nullValue()))
                .andExpect(jsonPath("$.preferences").value(nullValue()));
    }

    @Test
    void returnsConflictForDisallowedTransitions() throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        mvc.perform(bearer(post(path + "/reopen"), owner))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isOk());
        mvc.perform(draftUpdate(path, owner, "{}")).andExpect(status().isConflict());
        mvc.perform(bearer(post(path + "/submit"), owner)).andExpect(status().isConflict());
    }

    @Test
    void mapsOptimisticLockFailuresToConflict() throws Exception {
        String owner = patientToken();
        String path = createDraft(owner);
        String id = path.substring(path.lastIndexOf('/') + 1);
        doThrow(new OptimisticLockingFailureException("Synthetic conflict"))
                .when(service).updateDraft(any(), eq(id), any());

        mvc.perform(draftUpdate(path, owner, "{}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Appointment was updated by another request"));
    }

    private void expectNotFound(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Appointment not found"));
    }

    private String createDraft(String owner) throws Exception {
        MvcResult result = mvc.perform(bearer(post(APPOINTMENTS), owner))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.validationErrors").value(empty()))
                .andReturn();
        String id = JsonPath.read(result.getResponse().getContentAsString(), "$.appointmentId");
        String location = result.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).isEqualTo(APPOINTMENTS + "/" + id);
        return location;
    }

    private String patientToken() {
        return patientToken(UUID.randomUUID().toString());
    }

    private String patientToken(String id) {
        if (!patientRows.existsById(id)) {
            patientRows.save(new PatientJpaEntity(id, "Synthetic patient", id + "@example.test",
                    "0123456789", null, null));
        }
        when(patients.findById(id)).thenReturn(Optional.of(
                new Patient(id, "Synthetic patient", "patient@example.test", "0123456789", null, null)));
        return tokenFor(id, AccountHolderType.PATIENT, UserRole.PATIENT);
    }

    private String tokenFor(String holderId, AccountHolderType holderType, UserRole role) {
        String accountId = UUID.randomUUID().toString();
        UserAccount account = new UserAccount(accountId, holderType, holderId,
                "account@example.test", "unused-test-hash", Set.of(role));
        when(accounts.findById(accountId)).thenReturn(Optional.of(account));
        return tokens.issue(accountId);
    }

    private static String validDraft() {
        LocalDate date = LocalDate.now().plusDays(7).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        return """
                {"intake":{"visitType":"CONSULTATION","reasonForVisit":"Synthetic visit"},
                 "clinicalContext":{"age":30,"takingMedication":false},
                 "preferences":{"preferredDate":"%s","preferredStartTime":"10:00","preferredEndTime":"10:30"},
                 "resourceRequirements":{"requiredResources":["DOCTOR"]},
                 "triageConsent":{"automatedTriageAccepted":true,"informationConfirmed":true}}
                """.formatted(date);
    }

    private static MockHttpServletRequestBuilder draftUpdate(String path, String token, String json) {
        return bearer(put(path), token).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({PostgresAppointmentRepositoryTest.Config.class, SecurityConfig.class, JwtAccessTokens.class,
            AuthenticationService.class, BCryptPasswordHasher.class, PortalAuthenticationProvider.class,
            PortalJwtAuthenticationConverter.class, PatientAppointmentController.class,
            PatientProfileService.class, PatientFhirController.class, PatientFhirMapper.class,
            StaffAppointmentController.class, AppointmentLifecycleService.class,
            StaffAppointmentAccess.class, StaffAppointmentMonitoringService.class,
            AppointmentReminderService.class, AppointmentReminderJob.class, ProposalHolds.class, ProposalHoldExpiryJob.class,
            PatientResourceCatalog.class, PatientResourceCatalogController.class, PatientAppointmentResponses.class,
            AppointmentExceptionHandler.class, GlobalExceptionHandler.class})
    static class Config {
    }
}
