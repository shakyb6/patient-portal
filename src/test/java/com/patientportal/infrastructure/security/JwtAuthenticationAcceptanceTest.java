package com.patientportal.infrastructure.security;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.identity.AuthenticationService;
import com.patientportal.application.patient.PatientProfileService;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserAccount;
import com.patientportal.domain.identity.model.UserRole;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.presentation.controller.AuthController;
import com.patientportal.presentation.controller.PatientProfileController;
import com.patientportal.presentation.security.SecurityConfig;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(JwtAuthenticationAcceptanceTest.Config.class)
class JwtAuthenticationAcceptanceTest {
    private static final Instant ISSUED_AT = Instant.parse("2026-12-08T10:00:00Z");
    private static final byte[] TEST_KEY = testKey((byte) 1);
    private static final String TEST_SECRET = Base64.getEncoder().encodeToString(TEST_KEY);
    private static final String PASSWORD = "synthetic-test-password";
    private static final String PASSWORD_HASH = new BCryptPasswordHasher().hash(PASSWORD);
    private static final String LOGIN = "/api/auth/login";
    private static final String ME = "/api/auth/me";
    private static final String PROFILE = "/api/patient/profile";
    private static final String STAFF = "/api/staff/test";
    private static final String ADMIN = "/api/admin/test";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilter;
    @Autowired
    private UserAccountRepository accounts;
    @Autowired
    private PatientRepository patients;
    @Autowired
    private StaffRepository staff;
    @Autowired
    private JwtAccessTokens tokens;
    @Autowired
    private TestClock clock;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(accounts, patients, staff);
        clock.now = ISSUED_AT;
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
    }

    @Test
    void issuesAnHs256TokenAndResolvesTheExistingPrincipalWithoutASession() throws Exception {
        UserAccount owner = patient("101");
        String token = login(owner);
        Jwt jwt = tokens.decoder().decode(token);

        assertThat(jwt.getHeaders()).containsEntry("alg", "HS256");
        assertThat(jwt.getClaims()).containsOnlyKeys("iss", "aud", "sub", "iat", "exp");
        assertThat(jwt.getSubject()).isEqualTo(owner.getAccountId());
        assertThat(jwt.getIssuedAt()).isEqualTo(ISSUED_AT);
        assertThat(jwt.getExpiresAt()).isEqualTo(ISSUED_AT.plusSeconds(900));

        var me = mvc.perform(bearer(get(ME), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holderId").value(owner.getHolderId()))
                .andExpect(jsonPath("$.roles[0]").value("PATIENT"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andReturn();
        assertThat(me.getRequest().getSession(false)).isNull();
        mvc.perform(bearer(get(PROFILE), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientId").value(owner.getHolderId()));
    }

    @Test
    void rejectsIncorrectPasswordsInactiveAccountsAndIneligibleHoldersAtLogin() throws Exception {
        UserAccount owner = patient("102");
        mvc.perform(loginRequest(owner, "incorrect")).andExpect(status().isUnauthorized());
        owner.lock();
        mvc.perform(loginRequest(owner, PASSWORD)).andExpect(status().isUnauthorized());
        owner.activate();
        when(patients.findById(owner.getHolderId())).thenReturn(Optional.empty());
        mvc.perform(loginRequest(owner, PASSWORD)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsTokensAtTheExactExpiryBoundary() throws Exception {
        String token = login(patient("103"));
        Instant expiration = ISSUED_AT.plusSeconds(900);

        clock.now = expiration.minusNanos(1);
        mvc.perform(bearer(get(ME), token)).andExpect(status().isOk());
        clock.now = expiration;
        mvc.perform(bearer(get(ME), token)).andExpect(status().isUnauthorized());
        clock.now = expiration.plusNanos(1);
        mvc.perform(bearer(get(ME), token)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMissingMalformedIncorrectlySignedAndWrongAlgorithmTokens() throws Exception {
        UserAccount owner = patient("104");
        JWTClaimsSet claims = standardClaims(owner).build();
        mvc.perform(get(ME)).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")));
        mvc.perform(bearer(get(ME), "malformed")).andExpect(status().isUnauthorized());
        expectUnauthorized(claims, JWSAlgorithm.HS256, testKey((byte) 2));
        expectUnauthorized(claims, JWSAlgorithm.HS384, TEST_KEY);
    }

    @Test
    void rejectsWrongIssuerOrAudienceAndMissingRequiredClaims() throws Exception {
        UserAccount owner = patient("105");
        expectUnauthorized(standardClaims(owner).issuer("another-issuer").build(), JWSAlgorithm.HS256, TEST_KEY);
        expectUnauthorized(standardClaims(owner).audience("another-api").build(), JWSAlgorithm.HS256, TEST_KEY);
        expectUnauthorized(standardClaims(owner).issuer(null).build(), JWSAlgorithm.HS256, TEST_KEY);
        expectUnauthorized(standardClaims(owner).audience((List<String>) null).build(), JWSAlgorithm.HS256, TEST_KEY);
        expectUnauthorized(standardClaims(owner).subject(null).build(), JWSAlgorithm.HS256, TEST_KEY);
        expectUnauthorized(standardClaims(owner).issueTime(null).build(), JWSAlgorithm.HS256, TEST_KEY);
        expectUnauthorized(standardClaims(owner).expirationTime(null).build(), JWSAlgorithm.HS256, TEST_KEY);
    }

    @Test
    void rejectsTokenLifetimesAbove900Seconds() throws Exception {
        UserAccount owner = patient("111");
        Instant issuedAt = ISSUED_AT.minusSeconds(10);
        JWTClaimsSet.Builder claims = standardClaims(owner).issueTime(Date.from(issuedAt));
        JWTClaimsSet atLimit = claims.expirationTime(Date.from(issuedAt.plusSeconds(900))).build();
        JWTClaimsSet aboveLimit = claims.expirationTime(Date.from(issuedAt.plusSeconds(901))).build();

        mvc.perform(bearer(get(ME), signedToken(atLimit, JWSAlgorithm.HS256, TEST_KEY)))
                .andExpect(status().isOk());
        expectUnauthorized(aboveLimit, JWSAlgorithm.HS256, TEST_KEY);
    }

    @Test
    void rejectsFutureIssuanceAndNonPositiveLifetimes() throws Exception {
        UserAccount owner = patient("112");
        expectUnauthorized(standardClaims(owner).issueTime(Date.from(ISSUED_AT.plusSeconds(1))).build(),
                JWSAlgorithm.HS256, TEST_KEY);
        expectUnauthorized(standardClaims(owner).expirationTime(Date.from(ISSUED_AT)).build(),
                JWSAlgorithm.HS256, TEST_KEY);
        expectUnauthorized(standardClaims(owner).expirationTime(Date.from(ISSUED_AT.minusSeconds(1))).build(),
                JWSAlgorithm.HS256, TEST_KEY);
    }

    @Test
    void rejectsPreviouslyIssuedTokensWhenTheAccountOrHolderBecomesIneligible() throws Exception {
        UserAccount owner = patient("106");
        String token = login(owner);
        owner.lock();
        mvc.perform(bearer(get(ME), token)).andExpect(status().isUnauthorized());
        owner.disable();
        mvc.perform(bearer(get(ME), token)).andExpect(status().isUnauthorized());
        owner.activate();
        when(patients.findById(owner.getHolderId())).thenReturn(Optional.empty());
        mvc.perform(bearer(get(ME), token)).andExpect(status().isUnauthorized());
        when(accounts.findById(owner.getAccountId())).thenReturn(Optional.empty());
        mvc.perform(bearer(get(ME), token)).andExpect(status().isUnauthorized());

        Staff administrator = new Staff("staff106", "Synthetic staff", "staff106@example.test", StaffType.ADMINISTRATOR);
        when(staff.findById(administrator.getStaffId())).thenReturn(Optional.of(administrator));
        UserAccount staffAccount = saveAccount("106-staff", administrator.getStaffId(), AccountHolderType.STAFF,
                UserRole.ADMIN);
        String staffToken = login(staffAccount);
        administrator.deactivate();
        mvc.perform(bearer(get(ME), staffToken)).andExpect(status().isUnauthorized());
    }

    @Test
    void usesCurrentRolesAndReturns403ForAuthenticatedUsersWithoutTheRouteRole() throws Exception {
        UserAccount owner = patient("107");
        String patientToken = login(owner);
        mvc.perform(bearer(get(STAFF), patientToken)).andExpect(status().isForbidden());
        mvc.perform(bearer(get(ADMIN), patientToken)).andExpect(status().isForbidden());

        Staff administrator = new Staff("staff107", "Synthetic staff", "staff107@example.test", StaffType.ADMINISTRATOR);
        when(staff.findById(administrator.getStaffId())).thenReturn(Optional.of(administrator));
        UserAccount staffAccount = saveAccount("107-staff", administrator.getStaffId(), AccountHolderType.STAFF,
                UserRole.ADMIN);
        String staffToken = login(staffAccount);
        mvc.perform(bearer(get(ADMIN), staffToken)).andExpect(status().isOk());
        mvc.perform(bearer(get(STAFF), staffToken)).andExpect(status().isOk());
        mvc.perform(bearer(get(PROFILE), staffToken)).andExpect(status().isForbidden());

        saveAccount("107-staff", administrator.getStaffId(), AccountHolderType.STAFF, UserRole.OFFICE_STAFF);
        mvc.perform(bearer(get(ADMIN), staffToken)).andExpect(status().isForbidden());
        mvc.perform(bearer(get(STAFF), staffToken)).andExpect(status().isOk());
        mvc.perform(bearer(get(ME), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("OFFICE_STAFF"));
    }

    @Test
    void profileReadsAndWritesUseTheTokenHolderAndRequireNoCsrfToken() throws Exception {
        UserAccount owner = patient("108");
        UserAccount other = patient("109");
        String token = login(owner);
        mvc.perform(bearer(get(PROFILE).param("patientId", other.getHolderId()), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.patientId").value(owner.getHolderId()));

        mvc.perform(bearer(put(PROFILE).param("patientId", other.getHolderId()), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phoneNumber":"0123456789",
                                 "address":{"addressLine1":"Test Road","city":"Test City","state":"Test State",
                                            "postalCode":"12345","country":"Test Country"},
                                 "emergencyContact":{"contactName":"Synthetic Contact","relationship":"Friend",
                                                     "phoneNumber":"9876543210"}}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientId").value(owner.getHolderId()))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        verify(patients).save(argThat(patient -> patient.getPatientId().equals(owner.getHolderId())));
        verify(patients, never()).findById(other.getHolderId());
        verify(patients, never()).save(argThat(patient -> patient.getPatientId().equals(other.getHolderId())));
        mvc.perform(bearer(post("/outside-api"), token)).andExpect(status().isForbidden());
    }

    @Test
    void ignoresCookieQueryAndSessionCredentialsAndRetiresTheLegacyEndpoints() throws Exception {
        UserAccount owner = patient("110");
        String token = login(owner);
        mvc.perform(get(ME).cookie(new Cookie("access_token", token))).andExpect(status().isUnauthorized());
        mvc.perform(get(ME).param("access_token", token)).andExpect(status().isUnauthorized());
        AuthenticatedUser principal = new AuthenticatedUser(
                owner.getAccountId(), owner.getHolderType(), owner.getHolderId(), owner.getRoles());
        var oldAuthentication = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, PortalAuthenticationProvider.authoritiesFor(principal));
        MockHttpSession oldSession = new MockHttpSession();
        oldSession.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(oldAuthentication));
        mvc.perform(get(ME).session(oldSession)).andExpect(status().isUnauthorized());
        mvc.perform(bearer(get("/api/auth/csrf"), token)).andExpect(status().isNotFound());
        mvc.perform(bearer(post("/api/auth/logout"), token)).andExpect(status().isNotFound());
        mvc.perform(bearer(post("/api/auth/refresh"), token)).andExpect(status().isNotFound());
    }

    @Test
    void failsStartupWhenSigningKeyIsMissing() {
        new ApplicationContextRunner().withUserConfiguration(JwtAccessTokens.class)
                .withPropertyValues("portal.jwt.secret=")
                .run(context -> assertThat(context.getStartupFailure())
                        .hasRootCauseMessage("PORTAL_JWT_SECRET must contain at least 32 Base64-encoded random bytes"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid!", "c2hvcnQ="})
    void failsStartupWhenSigningKeyIsMalformedOrTooShort(String secret) {
        new ApplicationContextRunner().withUserConfiguration(JwtAccessTokens.class)
                .withPropertyValues("portal.jwt.secret=" + secret)
                .run(context -> assertThat(context.getStartupFailure())
                        .hasRootCauseMessage("PORTAL_JWT_SECRET must contain at least 32 Base64-encoded random bytes"));
    }

    private String login(UserAccount account) throws Exception {
        var result = mvc.perform(loginRequest(account, PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andReturn();
        assertThat(result.getRequest().getSession(false)).isNull();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private static MockHttpServletRequestBuilder loginRequest(UserAccount account, String password) {
        return post(LOGIN).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(account.getEmail(), password));
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private void expectUnauthorized(JWTClaimsSet claims, JWSAlgorithm algorithm, byte[] key) throws Exception {
        mvc.perform(bearer(get(ME), signedToken(claims, algorithm, key))).andExpect(status().isUnauthorized());
    }

    private static JWTClaimsSet.Builder standardClaims(UserAccount account) {
        return new JWTClaimsSet.Builder()
                .issuer("patient-portal").audience("patient-portal-api").subject(account.getAccountId())
                .issueTime(Date.from(ISSUED_AT)).expirationTime(Date.from(ISSUED_AT.plusSeconds(900)));
    }

    private static String signedToken(JWTClaimsSet claims, JWSAlgorithm algorithm, byte[] key) throws JOSEException {
        SignedJWT jwt = new SignedJWT(new JWSHeader(algorithm), claims);
        jwt.sign(new MACSigner(key));
        return jwt.serialize();
    }

    private UserAccount patient(String id) {
        UserAccount account = saveAccount(id, "patient" + id, AccountHolderType.PATIENT, UserRole.PATIENT);
        when(patients.findById(account.getHolderId())).thenReturn(Optional.of(
                new Patient(account.getHolderId(), "Synthetic patient", account.getEmail(), "0123456789", null, null)));
        return account;
    }

    private UserAccount saveAccount(String id, String holderId, AccountHolderType type, UserRole role) {
        UserAccount account = new UserAccount("account" + id, type, holderId,
                "account" + id + "@example.test", PASSWORD_HASH, Set.of(role));
        when(accounts.findByEmail(account.getEmail())).thenReturn(Optional.of(account));
        when(accounts.findById(account.getAccountId())).thenReturn(Optional.of(account));
        return account;
    }

    private static byte[] testKey(byte value) {
        byte[] key = new byte[64];
        Arrays.fill(key, value);
        return key;
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfig.class, AuthController.class, PatientProfileController.class, TestRoutes.class,
            AuthenticationService.class, PatientProfileService.class, PortalAuthenticationProvider.class,
            PortalJwtAuthenticationConverter.class, BCryptPasswordHasher.class})
    static class Config {
        @Bean
        JwtAccessTokens accessTokens(TestClock clock) {
            return new JwtAccessTokens(TEST_SECRET, clock);
        }

        @Bean
        TestClock clock() {
            return new TestClock();
        }

        @Bean
        UserAccountRepository accounts() {
            return mock(UserAccountRepository.class);
        }

        @Bean
        PatientRepository patients() {
            return mock(PatientRepository.class);
        }

        @Bean
        StaffRepository staff() {
            return mock(StaffRepository.class);
        }
    }

    @RestController
    static class TestRoutes {
        @GetMapping({STAFF, ADMIN})
        String protectedRoute() {
            return "allowed";
        }

        @PostMapping("/outside-api")
        String outsideApi() {
            return "allowed";
        }
    }

    private static final class TestClock extends Clock {
        private Instant now = ISSUED_AT;

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);
        }
    }
}
