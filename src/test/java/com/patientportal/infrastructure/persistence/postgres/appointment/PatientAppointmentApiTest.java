package com.patientportal.infrastructure.persistence.postgres.appointment;

import com.jayway.jsonpath.JsonPath;
import com.patientportal.application.appointment.AppointmentRequestService;
import com.patientportal.application.appointment.SlotGenerationService;
import com.patientportal.application.identity.AuthenticationService;
import com.patientportal.application.triage.TriageEngine;
import com.patientportal.application.triage.TriageEngineUnavailableException;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.policy.VisitSchedulingPolicy;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserAccount;
import com.patientportal.domain.identity.model.UserRole;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.model.Room;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.service.ResourceAvailabilityService;
import com.patientportal.domain.triage.model.TriageAssessmentStatus;
import com.patientportal.domain.triage.model.TriageReasonCode;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import com.patientportal.infrastructure.security.BCryptPasswordHasher;
import com.patientportal.infrastructure.security.JwtAccessTokens;
import com.patientportal.infrastructure.security.PortalAuthenticationProvider;
import com.patientportal.infrastructure.security.PortalJwtAuthenticationConverter;
import com.patientportal.presentation.controller.PatientAppointmentController;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(PatientAppointmentApiTest.Config.class)
@TestPropertySource(properties = "portal.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@EnabledIfEnvironmentVariable(named = "APPOINTMENT_TEST_JDBC_URL", matches = "jdbc:postgresql:.*")
class PatientAppointmentApiTest {
    private static final String APPOINTMENTS = "/api/patient/appointments";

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
    private StaffRepository staff;
    @Autowired
    private AppointmentRepository appointments;
    @Autowired
    private SlotGenerationService slots;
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

    @BeforeEach
    void setUp() {
        reset(slots);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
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
            "LAB, false, VALIDATED"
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
        verifyNoInteractions(engine, assessments);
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
        verify(engine).score(new TriageEngine.Input(visitType));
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
        String id = UUID.randomUUID().toString();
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
            AppointmentExceptionHandler.class, GlobalExceptionHandler.class})
    static class Config {
        @Bean
        StaffRepository staffRepository() {
            return mock(StaffRepository.class);
        }
    }
}
