package com.patientportal.infrastructure.persistence.postgres.records;

import com.jayway.jsonpath.JsonPath;
import com.patientportal.application.identity.AuthenticationService;
import com.patientportal.application.notification.NotificationAlerts;
import com.patientportal.application.notification.NotificationPortalService;
import com.patientportal.application.records.InsuranceService;
import com.patientportal.application.records.PatientRecordsService;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserAccount;
import com.patientportal.domain.identity.model.UserRole;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.notification.model.Notification;
import com.patientportal.domain.notification.model.Notification.Type;
import com.patientportal.domain.notification.repository.NotificationRepository;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.records.model.Bill;
import com.patientportal.domain.records.model.InsurancePolicy;
import com.patientportal.domain.records.model.InsurancePolicy.Status;
import com.patientportal.domain.records.model.LabReport;
import com.patientportal.domain.records.repository.BillRepository;
import com.patientportal.domain.records.repository.InsurancePolicyRepository;
import com.patientportal.domain.records.repository.LabReportRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.infrastructure.initialization.DemoPatientInitializer;
import com.patientportal.infrastructure.initialization.DemoRecordsInitializer;
import com.patientportal.infrastructure.persistence.postgres.notification.adapter.PostgresNotificationRepository;
import com.patientportal.infrastructure.persistence.postgres.notification.adapter.PostgresReminderSettingsRepository;
import com.patientportal.infrastructure.persistence.postgres.notification.entity.NotificationJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.notification.mapper.NotificationMapper;
import com.patientportal.infrastructure.persistence.postgres.notification.repository.NotificationJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.adapter.PostgresPatientRepository;
import com.patientportal.infrastructure.persistence.postgres.patient.entity.PatientJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.patient.mapper.PatientMapper;
import com.patientportal.infrastructure.persistence.postgres.patient.repository.PatientJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.records.adapter.PostgresBillRepository;
import com.patientportal.infrastructure.persistence.postgres.records.adapter.PostgresInsurancePolicyRepository;
import com.patientportal.infrastructure.persistence.postgres.records.adapter.PostgresLabReportRepository;
import com.patientportal.infrastructure.persistence.postgres.records.entity.BillJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.records.mapper.BillMapper;
import com.patientportal.infrastructure.persistence.postgres.records.mapper.InsurancePolicyMapper;
import com.patientportal.infrastructure.persistence.postgres.records.mapper.LabReportMapper;
import com.patientportal.infrastructure.persistence.postgres.records.repository.BillJpaRepository;
import com.patientportal.infrastructure.security.BCryptPasswordHasher;
import com.patientportal.infrastructure.security.JwtAccessTokens;
import com.patientportal.infrastructure.security.PortalAuthenticationProvider;
import com.patientportal.infrastructure.security.PortalJwtAuthenticationConverter;
import com.patientportal.presentation.controller.PatientInsuranceController;
import com.patientportal.presentation.controller.PatientNotificationController;
import com.patientportal.presentation.controller.AdminReminderSettingsController;
import com.patientportal.presentation.controller.PatientRecordsController;
import com.patientportal.presentation.controller.StaffInsuranceController;
import com.patientportal.presentation.exception.GlobalExceptionHandler;
import com.patientportal.presentation.exception.NotificationExceptionHandler;
import com.patientportal.presentation.exception.RecordsExceptionHandler;
import com.patientportal.presentation.security.SecurityConfig;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(PatientRecordsApiTest.Config.class)
@ActiveProfiles("dev")
@TestPropertySource(properties = "portal.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@EnabledIfEnvironmentVariable(named = "APPOINTMENT_TEST_JDBC_URL", matches = "jdbc:postgresql:.*")
class PatientRecordsApiTest {
    private static final String INSURANCE = "/api/patient/insurance";
    private static final String REVIEW = "/api/staff/insurance";
    private static final String BILLS = "/api/patient/bills";
    private static final String REPORTS = "/api/patient/lab-reports";
    private static final String NOTIFICATIONS = "/api/patient/notifications";
    private static final String SETTINGS = "/api/admin/reminder-settings";
    private static final String VERIFIED = "{\"status\":\"VERIFIED\"}";
    private static final Instant NOW = Instant.parse("2026-02-06T10:00:00Z");
    private static final LocalDate DATE = LocalDate.of(2026, 2, 6);

    @Autowired private WebApplicationContext context;
    @Autowired @Qualifier("springSecurityFilterChain") private Filter security;
    @Autowired private JwtAccessTokens tokens;
    @Autowired private UserAccountRepository accounts;
    @Autowired private PatientRepository patients;
    @Autowired private StaffRepository staff;
    @Autowired private BillRepository bills;
    @Autowired private LabReportRepository reports;
    @Autowired private DemoPatientInitializer demoPatients;
    @Autowired private DemoRecordsInitializer demoRecords;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private NotificationRepository notifications;
    @MockitoSpyBean private InsurancePolicyRepository policies;
    @PersistenceContext private EntityManager entityManager;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
    }

    @Test
    void patientCanSubmitReadAndTrackVerificationWithoutChangingOwnershipOrStatus() throws Exception {
        String patientId = newPatient();
        String anotherPatient = newPatient();
        String owner = patientToken(patientId);
        String other = patientToken(anotherPatient);
        String reviewer = newId();
        String office = staffToken(reviewer, UserRole.OFFICE_STAFF, true);
        var result = mvc.perform(json(post(INSURANCE), owner, """
                {"insurerName":" Synthetic insurer ","memberNumber":" 00028 ","groupNumber":" 03 ",
                 "patientId":"%s","status":"VERIFIED","reviewedByStaffId":"forged"}
                """.formatted(anotherPatient))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.memberNumber").doesNotHaveJsonPath()).andReturn();
        String id = JsonPath.read(result.getResponse().getContentAsString(), "$.insuranceId");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo(INSURANCE + "/" + id);

        mvc.perform(bearer(get(INSURANCE + "/" + id), other)).andExpect(status().isNotFound());
        mvc.perform(bearer(get(INSURANCE), other)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(bearer(get(INSURANCE + "/" + id), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.patientId").value(patientId)).andExpect(jsonPath("$.memberNumber").value("00028"))
                .andExpect(jsonPath("$.groupNumber").value("03")).andExpect(jsonPath("$.reviewedByStaffId").doesNotHaveJsonPath());
        mvc.perform(bearer(get(REVIEW).param("size", "100"), office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].insuranceId", hasItem(id)))
                .andExpect(jsonPath("$.items[*].memberNumber").isEmpty());
        mvc.perform(bearer(get(REVIEW + "/" + id), office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.memberNumber").value("00028"));

        review(office, id, VERIFIED).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("VERIFIED"));
        review(office, id, VERIFIED).andExpect(status().isConflict());
        assertThat(policies.findById(id).orElseThrow()).satisfies(policy -> {
            assertThat(policy.reviewedByStaffId()).isEqualTo(reviewer);
            assertThat(policy.reviewedAt()).isEqualTo(NOW);
        });
        mvc.perform(bearer(get(NOTIFICATIONS), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].type").value("INSURANCE_VERIFIED"))
                .andExpect(jsonPath("$.items[0].sourceId").value(id))
                .andExpect(jsonPath("$.items[0].title").value("Insurance verified"))
                .andExpect(jsonPath("$.items[*].memberNumber").isEmpty())
                .andExpect(jsonPath("$.items[*].reviewedByStaffId").isEmpty());
        mvc.perform(bearer(get(NOTIFICATIONS), other)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(bearer(get(REVIEW).param("size", "100"), office)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.insuranceId == '%s')]".formatted(id)).isEmpty());
        String correction = submit(owner);
        assertThat(correction).isNotEqualTo(id);
        mvc.perform(bearer(get(INSURANCE), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].status").value(org.hamcrest.Matchers.containsInAnyOrder("VERIFIED", "PENDING_REVIEW")));
    }

    @Test
    void rejectionRequiresReasonAndPatientCanReadIt() throws Exception {
        String owner = patientToken(newPatient());
        String id = submit(owner);
        String office = staffToken(newId(), UserRole.OFFICE_STAFF, true);
        review(office, id, "{\"status\":\"REJECTED\"}").andExpect(status().isBadRequest());
        review(office, id, "{\"status\":\"PENDING_REVIEW\"}").andExpect(status().isBadRequest());
        review(office, id, "{\"status\":\"unknown\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        review(office, id, "{\"status\":\"REJECTED\",\"rejectionReason\":\"  Member number could not be verified  \"}")
                .andExpect(status().isOk());
        mvc.perform(bearer(get(INSURANCE + "/" + id), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Member number could not be verified"));
        mvc.perform(bearer(get(NOTIFICATIONS), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].type").value("INSURANCE_REJECTED"))
                .andExpect(jsonPath("$.items[0].rejectionReason").doesNotHaveJsonPath());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"insurerName\":\"  \",\"memberNumber\":\"00\"}",
            "{\"insurerName\":\"Insurer\",\"memberNumber\":\"00\",\"groupNumber\":\" \"}"})
    void rejectsInvalidSubmissions(String body) throws Exception {
        String patient = newPatient();
        mvc.perform(json(post(INSURANCE), patientToken(patient), body)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        assertThat(policies.findByPatientId(patient)).isEmpty();
    }

    @Test
    void onlyActiveOfficeStaffCanAccessReviewRoutes() throws Exception {
        String patient = patientToken(newPatient());
        String id = submit(patient);
        String admin = staffToken(newId(), UserRole.ADMIN, true);
        String inactiveStaff = staffToken(newId(), UserRole.OFFICE_STAFF, false);
        String disabledId = newId();
        var disabled = new UserAccount(disabledId, AccountHolderType.STAFF, newId(), "disabled@example.test",
                "test-hash", Set.of(UserRole.OFFICE_STAFF));
        disabled.disable();
        when(accounts.findById(disabledId)).thenReturn(Optional.of(disabled));

        for (String path : List.of(REVIEW, REVIEW + "/" + id)) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(bearer(get(path), patient)).andExpect(status().isForbidden());
            mvc.perform(bearer(get(path), admin)).andExpect(status().isForbidden());
        }
        review(patient, id, VERIFIED).andExpect(status().isForbidden());
        review(admin, id, VERIFIED).andExpect(status().isForbidden());
        review(tokens.issue(disabledId), id, VERIFIED).andExpect(status().isUnauthorized());
        review(inactiveStaff, id, VERIFIED).andExpect(status().isUnauthorized());
        review("invalid", id, VERIFIED).andExpect(status().isUnauthorized());
        String office = staffToken(newId(), UserRole.OFFICE_STAFF, true);
        mvc.perform(bearer(get(INSURANCE), office)).andExpect(status().isForbidden());
        mvc.perform(bearer(get(REVIEW).param("size", "101"), office)).andExpect(status().isBadRequest());
        review(office, newId(), VERIFIED).andExpect(status().isNotFound());
        assertThat(policies.findById(id).orElseThrow().status()).isEqualTo(Status.PENDING_REVIEW);
    }

    @Test
    void servesOnlyOwnedBillsAndReportsAndKeepsThemReadOnly() throws Exception {
        String id = newPatient();
        String owner = patientToken(id);
        String other = patientToken(newPatient());
        Bill latestBill = new Bill("a-" + newId(), id, "Bill-A", DATE, "Synthetic visit", new BigDecimal("12.30"), "INR");
        Bill nextBill = new Bill("b-" + newId(), id, "Bill-B", DATE, "Synthetic follow-up", new BigDecimal("0.00"), "INR");
        LabReport report = new LabReport("a-" + newId(), id, "Lab-A", "Synthetic report", DATE, "Line one\nLine two");
        LabReport later = new LabReport("b-" + newId(), id, "Lab-B", "Synthetic later report", DATE.plusDays(1), "Synthetic");
        bills.add(nextBill);
        bills.add(latestBill);
        reports.add(report);
        reports.add(later);

        mvc.perform(bearer(get(BILLS), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].billId", contains(latestBill.billId(), nextBill.billId())));
        mvc.perform(bearer(get(REPORTS), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].reportId", contains(later.reportId(), report.reportId())))
                .andExpect(jsonPath("$[*].resultText").isEmpty());
        mvc.perform(bearer(get(BILLS + "/" + latestBill.billId()), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.amountDue").value(12.30)).andExpect(jsonPath("$.currency").value("INR"));
        mvc.perform(bearer(get(REPORTS + "/" + report.reportId()), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.resultText").value(report.resultText()));
        for (String path : List.of(BILLS, REPORTS)) {
            mvc.perform(bearer(get(path), other)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(json(post(path), owner, "{}")).andExpect(status().isMethodNotAllowed());
        }
        for (String path : List.of(BILLS + "/" + latestBill.billId(), REPORTS + "/" + report.reportId())) {
            mvc.perform(bearer(get(path), other)).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Patient record not found"));
            mvc.perform(json(put(path), owner, "{}")).andExpect(status().isMethodNotAllowed());
        }
        assertThat(bills.findByIdAndPatientId(latestBill.billId(), id)).contains(latestBill);
        assertThat(reports.findByIdAndPatientId(report.reportId(), id)).contains(report);
    }

    @Test
    void concurrentInsuranceDecisionsCommitExactlyOneOutcome() throws Exception {
        String id = submit(patientToken(newPatient()));
        String verifier = newId();
        String rejecter = newId();
        String firstOffice = staffToken(verifier, UserRole.OFFICE_STAFF, true);
        String secondOffice = staffToken(rejecter, UserRole.OFFICE_STAFF, true);
        var beforeSave = new CyclicBarrier(2);
        doAnswer(invocation -> {
            beforeSave.await(10, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        }).when(AopTestUtils.<InsurancePolicyRepository>getUltimateTargetObject(policies))
                .saveDecision(argThat(policy -> policy.insuranceId().equals(id)));

        int first;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var verified = executor.submit(() -> review(firstOffice, id, VERIFIED).andReturn().getResponse().getStatus());
            var rejected = executor.submit(() -> review(secondOffice, id, """
                    {"status":"REJECTED","rejectionReason":"Synthetic policy mismatch"}
                    """).andReturn().getResponse().getStatus());
            first = verified.get(15, TimeUnit.SECONDS);
            assertThat(List.of(first, rejected.get(15, TimeUnit.SECONDS))).containsExactlyInAnyOrder(200, 409);
        }
        var saved = policies.findById(id).orElseThrow();
        assertThat(saved.status()).isEqualTo(first == 200 ? Status.VERIFIED : Status.REJECTED);
        assertThat(saved.reviewedByStaffId()).isEqualTo(first == 200 ? verifier : rejecter);
        assertThat(saved.rejectionReason()).isEqualTo(first == 200 ? null : "Synthetic policy mismatch");
        assertThat(notifications.findByPatientId(saved.patientId(), 0, 10).items())
                .extracting(Notification::type).containsExactly(first == 200 ? Type.INSURANCE_VERIFIED : Type.INSURANCE_REJECTED);
    }

    @Test
    void failedInsuranceWriteRollsBackDecisionAndAuditFields() throws Exception {
        String id = submit(patientToken(newPatient()));
        String office = staffToken(newId(), UserRole.OFFICE_STAFF, true);
        var before = policies.findById(id).orElseThrow();
        var transaction = new TransactionTemplate(transactions);
        assertThatThrownBy(() -> transaction.executeWithoutResult(ignored -> {
            entityManager.createNativeQuery("""
                    alter table {h-schema}insurance_policies add constraint reject_verified_insurance
                    check (status <> 'VERIFIED') not valid
                    """).executeUpdate();
            try {
                review(office, id, VERIFIED).andExpect(status().isOk());
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        })).isInstanceOf(DataIntegrityViolationException.class).hasStackTraceContaining("reject_verified_insurance");
        assertThat(policies.findById(id)).contains(before);
        assertThat(notifications.findByPatientId(before.patientId(), 0, 10).items()).isEmpty();
    }

    @Test
    void adminsConfigureSharedReminderIntervalAndOtherRolesAreDenied() throws Exception {
        String admin = staffToken(newId(), UserRole.ADMIN, true);
        String inactiveAdmin = staffToken(newId(), UserRole.ADMIN, false);
        String office = staffToken(newId(), UserRole.OFFICE_STAFF, true);
        String patient = patientToken(newPatient());
        mvc.perform(bearer(get(SETTINGS), admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.daysBefore").value(nullValue()));
        mvc.perform(get(SETTINGS)).andExpect(status().isUnauthorized());
        mvc.perform(bearer(get(SETTINGS), inactiveAdmin)).andExpect(status().isUnauthorized());
        mvc.perform(json(put(SETTINGS), inactiveAdmin, "{\"daysBefore\":3}")).andExpect(status().isUnauthorized());
        for (String forbidden : List.of(office, patient)) {
            mvc.perform(bearer(get(SETTINGS), forbidden)).andExpect(status().isForbidden());
            mvc.perform(json(put(SETTINGS), forbidden, "{\"daysBefore\":3}")).andExpect(status().isForbidden());
        }
        for (String invalid : List.of("{}", "{\"daysBefore\":0}", "{\"daysBefore\":91}", "{\"daysBefore\":2.5}")) {
            mvc.perform(json(put(SETTINGS), admin, invalid)).andExpect(status().isBadRequest());
        }
        mvc.perform(json(put(SETTINGS), admin, "{\"daysBefore\":3}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.daysBefore").value(3));
        mvc.perform(bearer(get(SETTINGS), admin)).andExpect(status().isOk()).andExpect(jsonPath("$.daysBefore").value(3));
        mvc.perform(json(put(SETTINGS), admin, "{\"daysBefore\":90}")).andExpect(status().isOk());
        mvc.perform(bearer(get(SETTINGS), admin)).andExpect(status().isOk()).andExpect(jsonPath("$.daysBefore").value(90));
    }

    @Test
    void notificationFeedPagesTiedTimestampsAndShowsVisitSpecificTitles() throws Exception {
        String patient = newPatient();
        String owner = patientToken(patient);
        String other = patientToken(newPatient());
        String office = staffToken(newId(), UserRole.OFFICE_STAFF, true);
        var booked = LocalDateTime.of(2026, 2, 8, 12, 0);
        String labSource = newId();
        String immunizationSource = newId();
        notifications.addIfAbsent(new Notification("b-" + newId(), patient, Type.APPOINTMENT_REMINDER, immunizationSource,
                NOW, VisitType.IMMUNIZATION, booked, null));
        notifications.addIfAbsent(new Notification("a-" + newId(), patient, Type.APPOINTMENT_REMINDER, labSource,
                NOW, VisitType.LAB, booked, null));
        mvc.perform(bearer(get(NOTIFICATIONS).param("size", "1"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2)).andExpect(jsonPath("$.items[0].sourceId").value(labSource))
                .andExpect(jsonPath("$.items[0].title").value("Lab test reminder"));
        mvc.perform(bearer(get(NOTIFICATIONS).param("size", "1").param("page", "1"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].sourceId").value(immunizationSource))
                .andExpect(jsonPath("$.items[0].title").value("Immunization reminder"));
        mvc.perform(bearer(get(NOTIFICATIONS).param("patientId", patient), other)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(bearer(get(NOTIFICATIONS).param("page", "-1"), owner)).andExpect(status().isBadRequest());
        mvc.perform(bearer(get(NOTIFICATIONS).param("page", "2147483647"), owner)).andExpect(status().isBadRequest());
        mvc.perform(bearer(get(NOTIFICATIONS), office)).andExpect(status().isForbidden());
        mvc.perform(bearer(get(NOTIFICATIONS), "invalid")).andExpect(status().isUnauthorized());
    }

    @Test
    void recordsRequireExistingPatientRows() {
        String missing = newId();
        assertThatThrownBy(() -> policies.add(InsurancePolicy.submit(newId(), missing, "Synthetic insurer", "001", null, NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> bills.add(new Bill(newId(), missing, "Bill", DATE, "Synthetic", BigDecimal.ZERO, "INR")))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> reports.add(new LabReport(newId(), missing, "Lab", "Synthetic report", DATE, "Synthetic")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void devSeedIsRepeatableAndPreservesRecordedDecisionsAndExistingBills() {
        demoPatients.initialize();
        when(staff.findById("S101")).thenReturn(Optional.of(
                new Staff("S101", "Demo office staff", "john@clinic.com", StaffType.OFFICE_STAFF)));
        Bill existing = new Bill("demo-bill-P101", "P101", "Already stored bill", DATE, "Synthetic preserved row",
                new BigDecimal("41.50"), "INR");
        bills.add(existing);
        demoRecords.initialize();
        var pending = policies.findById("demo-insurance-pending-P101").orElseThrow();
        var reviewed = pending.review(Status.REJECTED, "S101", NOW, "Reviewed demo record");
        policies.saveDecision(reviewed);

        demoRecords.initialize();

        assertThat(bills.findByPatientId("P101")).containsExactly(existing);
        assertThat(reports.findByPatientId("P101")).hasSize(1);
        assertThat(bills.findByPatientId("P102")).hasSize(1);
        assertThat(reports.findByPatientId("P102")).hasSize(1);
        assertThat(policies.findById(reviewed.insuranceId())).contains(reviewed);
        assertThat(policies.findByPatientId("P101")).hasSize(2);
        assertThat(policies.findByPatientId("P102")).hasSize(2);
        assertThat(policies.findById("demo-insurance-verified-P101").orElseThrow().status()).isEqualTo(Status.VERIFIED);
        assertThat(policies.findById("demo-insurance-rejected-P102").orElseThrow().status()).isEqualTo(Status.REJECTED);
    }

    private ResultActions review(String office, String id, String payload) throws Exception {
        return mvc.perform(json(post(REVIEW + "/" + id + "/decision"), office, payload));
    }

    private String submit(String patient) throws Exception {
        var result = mvc.perform(json(post(INSURANCE), patient,
                "{\"insurerName\":\"Synthetic insurer\",\"memberNumber\":\"001\"}"))
                .andExpect(status().isCreated()).andExpect(header().exists(HttpHeaders.LOCATION)).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.insuranceId");
    }

    private String newPatient() {
        String id = newId();
        patients.save(new Patient(id, "Synthetic patient", id + "@example.test", "0123456789", null, null));
        return id;
    }

    private String patientToken(String id) {
        return tokenFor(id, AccountHolderType.PATIENT, UserRole.PATIENT);
    }

    private String staffToken(String id, UserRole role, boolean active) {
        Staff person = new Staff(id, "Synthetic staff", id + "@example.test",
                role == UserRole.ADMIN ? StaffType.ADMINISTRATOR : StaffType.OFFICE_STAFF);
        if (!active) {
            person.deactivate();
        }
        when(staff.findById(id)).thenReturn(Optional.of(person));
        return tokenFor(id, AccountHolderType.STAFF, role);
    }

    private String tokenFor(String holderId, AccountHolderType type, UserRole role) {
        String accountId = newId();
        var account = new UserAccount(accountId, type, holderId, accountId + "@example.test", "test-hash", Set.of(role));
        when(accounts.findById(accountId)).thenReturn(Optional.of(account));
        return tokens.issue(accountId);
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String token, String body) {
        return bearer(request, token).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = {PatientJpaRepository.class, BillJpaRepository.class,
            NotificationJpaRepository.class})
    @Import({SecurityConfig.class, JwtAccessTokens.class, AuthenticationService.class, PortalAuthenticationProvider.class,
            PortalJwtAuthenticationConverter.class, BCryptPasswordHasher.class, GlobalExceptionHandler.class,
            RecordsExceptionHandler.class, PatientRecordsController.class, PatientInsuranceController.class,
            StaffInsuranceController.class, InsuranceService.class, PatientRecordsService.class,
            PostgresPatientRepository.class, PatientMapper.class, PostgresInsurancePolicyRepository.class,
            InsurancePolicyMapper.class, PostgresBillRepository.class, BillMapper.class, PostgresLabReportRepository.class,
            LabReportMapper.class, DemoPatientInitializer.class, DemoRecordsInitializer.class,
            NotificationAlerts.class, NotificationPortalService.class, PatientNotificationController.class,
            AdminReminderSettingsController.class, NotificationExceptionHandler.class, NotificationMapper.class,
            PostgresNotificationRepository.class, PostgresReminderSettingsRepository.class})
    static class Config {
        @Bean
        DataSource dataSource() {
            var source = new DriverManagerDataSource(System.getenv("APPOINTMENT_TEST_JDBC_URL"));
            source.setUsername(System.getenv().getOrDefault("APPOINTMENT_TEST_DB_USER", "postgres"));
            source.setPassword(System.getenv().getOrDefault("APPOINTMENT_TEST_DB_PASSWORD", ""));
            return source;
        }

        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource source) throws SQLException {
            String schema = "records_test_" + newId().replace("-", "");
            try (var connection = source.getConnection(); var statement = connection.createStatement()) {
                statement.execute("create schema " + schema);
            }
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(source);
            factory.setPackagesToScan(PatientJpaEntity.class.getPackageName(), BillJpaEntity.class.getPackageName(),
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
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }

        @Bean
        UserAccountRepository accountRepository() {
            return mock(UserAccountRepository.class);
        }

        @Bean
        StaffRepository staffRepository() {
            return mock(StaffRepository.class);
        }
    }
}
