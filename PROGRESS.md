


# Patient Portal Progress

## Resource reservation PostgreSQL persistence verified on 2026-12-09

- Added a separate JPA entity, mapper, Spring Data repository, and PostgreSQL adapter behind the existing domain repository interface. PostgreSQL stores one allocation row per reservation and resource type. The framework-independent restoration factory validates stored state and restores immutable resource assignments.
- Reserved and released reservations round trip with exact slot, reservation, and release timestamps. The adapter preserves booking details, permits identical saves, and rejects attempts to remove or replace a stored release. Optimistic locking protects overlapping releases of the same reservation.
- The 30 focused tests passed, including 7 new PostgreSQL integration cases. The full `mvn test` run against disposable PostgreSQL 18.6 passed all 184 cases with zero failures, errors, or skips. Scheduling, availability, double-booking prevention, booking coordination, and APIs remain pending. [CURRENT_TASK.md](CURRENT_TASK.md)

## Resource reservation domain verified on 2026-12-09

- Added the immutable `ResourceReservation` aggregate and a domain repository contract with `save` and `findById`. A reservation links to its appointment by ID and reuses `TimeSlot` and `ResourceType` to record one concrete ID per allocated type.
- Reservations require a future slot and at least one valid allocation. Release creates a new terminal state and retains the original booking details. The tests cover defensive copying, reservation and release time boundaries, and repeated release rejection.
- All 23 focused domain cases passed. The full `mvn test` run passed all 177 cases with zero failures, errors, or skips, including the existing integration tests against disposable PostgreSQL 18.6. [ResourceReservationTest.java](src/test/java/com/patientportal/domain/reservation/model/ResourceReservationTest.java)

## Mock triage orchestration verified on 2026-12-09

- Added internal start and retry operations backed by a deterministic engine that returns 50 from a visit-type-only input. Existing Appointment guards require a validated, consenting consultation or follow-up at entry.
- ROUTINE, SOON, and URGENT advance to `AWAITING_PROPOSAL`. EMERGENCY refers the appointment to clinical staff and retains its score in the completed assessment. Scheduling owns the future same-day slot check for URGENT scores of 61–80 and the clinical referral fallback.
- Expected engine unavailability and invalid or missing scores move both aggregates to pending review with distinct audit reasons. Explicit retry keeps the assessment ID and appends audit entries. Unexpected errors propagate and writes to both aggregates share a transaction.
- A repeated start preserves the first assessment. PostgreSQL tests verified that overlapping starts can both score but commit only one assessment, and that a database write failure rolls back both aggregates.
- `mvn test` passed all 154 cases with zero failures, errors, or skips. The run included 27 new application cases, 5 new orchestration cases against disposable PostgreSQL 18.6, and the existing PostgreSQL and JWT suites. The workflow is internal. Patient submission invokes no engine, and trained ML, clinical handoff, and scheduling remain pending. [CURRENT_TASK.md](CURRENT_TASK.md)

## Triage assessment PostgreSQL persistence verified on 2026-12-09

- Added a separate JPA entity, audit embeddable, mapper, Spring Data repository, and PostgreSQL adapter behind `TriageAssessmentRepository`. The domain restores immutable assessments and validates stored lifecycle and result consistency without invoking business transitions.
- PostgreSQL round trips all four assessment states, absent and zero scores, and ordered audit entries with exact timestamps. Updates append to the stored audit history. The tests verify optimistic locking for overlapping lifecycle and audit-only updates when callers load, change, and save in the same transaction.
- `mvn test` passed all 122 cases with zero failures, errors, or skips. This includes 8 new triage repository cases against disposable PostgreSQL 18.6 and 2 new restoration cases. Production database migrations remain pending.

## Conditional appointment validation and routing verified on 2026-12-09

- Information confirmation remains required for every visit type. Patient resource selection is optional at submission. Consultation and follow-up still require the existing clinical context. Planned services can omit it, and supplied clinical data is preserved and checked for inconsistencies.
- Consultation and follow-up require affirmative ML consent to start or retry triage. Otherwise valid requests with unanswered consent remain `VALIDATED`. Otherwise valid symptom-based requests with declined consent are saved as `REFERRED_TO_CLINICAL_STAFF`. Invalid submissions still persist as `INVALID` with their errors.
- Lab, immunization, and procedure requests bypass ML regardless of any supplied consent value. They submit as `VALIDATED` and can advance to `AWAITING_PROPOSAL` through the guarded domain transition. The patient API paths, DTOs, JWT and ownership checks, and PostgreSQL mappings are unchanged.
- Detailed service eligibility, clinical escalation beyond the consent-decline referral, audit changes, and system resource and slot allocation are deferred. The existing proposal resource check remains in place.
- `mvn test` passed all 112 cases against disposable PostgreSQL 18.6 where applicable, with zero failures, errors, or skips. This includes 25 added PostgreSQL cases and 3 added HTTP cases covering conditional validation, consent outcomes, and guarded routing. [Appointment integration tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/appointment/PostgresAppointmentRepositoryTest.java) · [Appointment HTTP tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/appointment/PatientAppointmentApiTest.java)

## Triage result simplified on 2026-12-09

- `TriageResult` now stores a required `UrgencyScore` and derives the band. Visit type, duration, and resource recommendations are deferred. The assessment lifecycle and audit rules are preserved.
- `mvn test` passed all 84 cases with zero failures, errors, or skips, including 37 triage domain cases and 47 existing cases. The appointment tests ran against disposable PostgreSQL 18.6. [CURRENT_TASK.md](CURRENT_TASK.md)

## Triage assessment domain completed on 2026-12-08

- Added the immutable `TriageAssessment` aggregate and domain repository interface. The assessment links to an appointment by ID and uses independent in-progress, pending-review, completed, and referred states.
- Added urgency and result value objects and ordered audit entries with enum events and reason codes. The tests cover every provisional score boundary, every allowed and rejected state-and-operation combination, immutable resource and audit data, and timestamp ordering.
- `mvn test` passed 87 cases with zero failures, errors, or skips. This includes 40 triage domain cases and the 47 existing appointment, PostgreSQL, JWT, and demo-profile cases. Persistence adapters, application orchestration, and AI integration remain outside this increment. [CURRENT_TASK.md](CURRENT_TASK.md)

## Patient appointment REST API completed on 2026-12-08

- Added five JWT-protected patient routes under `/api/patient/appointments` for creating, reading, replacing, submitting, and reopening an owned request. The routes reuse the application service and its ownership and validation checks.
- Drafts preserve missing values and null versus empty collections. Submission returns the saved status and field errors, and correction retains the original reference.
- Added structured appointment errors for invalid input, application access denial, not-found or other-patient requests, invalid state transitions, and optimistic-lock conflicts. Missing or invalid tokens and wrong roles use the existing security responses.
- `mvn test` passed 47 cases with zero failures, errors, or skips. The 12 new HTTP cases used signed JWTs and disposable PostgreSQL 18.6 for appointment storage. An injected exception verified the HTTP `409` response, and the existing repository suite verified real concurrent update rejection. [CURRENT_TASK.md](CURRENT_TASK.md)

## JWT verification findings resolved on 2026-12-08

- The Spring Security validator now requires `iat` and `exp`, rejects future issuance and nonpositive lifetimes, and enforces a maximum lifetime of 900 seconds. Exact expiry rejection is preserved.
- Demo patient, staff, and account seeding runs only when `dev` is an active Spring profile. Mocked runner tests verified no seeding with the default profile, `prod`, or fallback-only `dev`, and confirmed initializer calls under active `dev`.
- `mvn test` passed all 35 cases with zero failures, errors, or skips. The run included 14 JWT acceptance tests, 4 profile tests, and 17 appointment integration tests against disposable PostgreSQL 18.6. [CURRENT_TASK.md](CURRENT_TASK.md)

## JWT access-token migration completed on 2026-12-08

- Login issues HS256 access tokens with a 900-second lifetime. The stateless API accepts bearer headers and rejects tokens at their exact expiration instant. Configure `PORTAL_JWT_SECRET` externally with at least 32 randomly generated bytes encoded as Base64.
- The bearer authentication converter reloads the account and holder, retains `AuthenticatedUser`, and applies current roles. The tests verified HTTP 401 for invalid authentication, HTTP 403 for insufficient roles, and patient profile ownership.
- The session CSRF-token and logout routes were retired. The CSRF exemption applies to the bearer-only API. Client logout discards the token, and copies may still work until expiry while the account remains eligible.
- `mvn test` passed all 29 cases, with zero failures, errors, or skips. The 12 JWT acceptance cases used the real security chain with mocked account and holder repositories. The 17 appointment integration cases used disposable PostgreSQL 18.6. [CURRENT_TASK.md](CURRENT_TASK.md)
- A separate Spring bean-registration check confirmed that the demo-data runner is absent with the default and `prod` profiles and present with `dev`. The check did not invoke the runner or create demo accounts. [PatientPortalApplication.java](src/main/java/com/patientportal/PatientPortalApplication.java)

### Deferred production security improvements

- Verify deployment HTTPS, signing-key generation, storage and rotation, and token redaction in logs. Run an end-to-end JWT login and access check against disposable PostgreSQL with synthetic accounts.
- Keep the `dev` profile disabled in production. Base configuration still enables Hibernate schema auto-update. Scope auto-update to development and use versioned migrations in deployment. [Production security requirements](SPECIFICATION.md#deferred-production-security-improvements)

## Appointment submission validation completed on 2026-12-08

- The service saves successful submissions as `VALIDATED` and failed submissions as `INVALID` with errors from both existing validators. Reopening and correcting a request retains its original reference.
- Submission checks ownership against the authenticated patient and reloads the account by ID to verify its active status, holder type, holder ID, and current PATIENT role before changing the draft.
- `mvn test` passed all 17 cases against disposable PostgreSQL 18.6 using synthetic data, with zero failures, errors, or skips. The suite includes 12 new service acceptance cases and 5 existing persistence cases. Appointment storage uses PostgreSQL in these tests, and account and patient repositories are mocked. [CURRENT_TASK.md](CURRENT_TASK.md)

## Requirements review on 2026-12-08

Compared [SPECIFICATION.md](SPECIFICATION.md), [AGENTS.md](AGENTS.md), and [CURRENT_TASK.md](CURRENT_TASK.md) with the current Java source and test suite. The status below distinguishes implemented behavior from acceptance criteria verified by tests.

### Completed

| Requirement | Verified progress |
| --- | --- |
| Architecture and existing aggregates (§§3–4) | The four layers and configuration are present. Patient, UserAccount, Staff, and Appointment are framework-independent domain models with repository interfaces. PostgreSQL adapters use separate JPA entities and mappers. AppointmentProposal is owned by Appointment as a value object. |
| Account provisioning (AUTH-01–03) | Source confirms internal provisioning for established patients and active, eligible staff, with email matching and duplicate-account checks. The roles are PATIENT, OFFICE_STAFF, and ADMIN. BCrypt hashes are used for login, inactive accounts are rejected, and there is no public registration endpoint. |
| JWT authentication and authorization (AUTH-04–06) | Login, bearer validation, exact expiry, current account and role checks, HTTP 401/403, and profile ownership are covered by the authentication suite. |
| Appointment persistence and draft data (APT-01–03, §3) | PostgreSQL stores the full aggregate using relational columns and collection tables. Tests verify incomplete drafts, null and empty collections, order and duplicates, precise timestamps, historical states, ownership on lookup, and concurrent update rejection on the same appointment. The entity mapping declares uniqueness for request references and appointment numbers. |
| Patient appointment request API (APT-01–06, §13) | A patient can create, read, edit, submit, and reopen their own request over HTTP. Validation, status tracking by ID, role checks, and ownership are verified. |

### Partial

| Requirement | Implemented and remaining |
| --- | --- |
| Patient profile (PAT-01–03) | GET and PUT select the patient from the authenticated principal. The JWT suite verifies HTTP profile ownership using mocked repositories. PUT validates contact fields and preserves name and email. When address or emergency contact is omitted, the nested DTO has no required-object constraint and the controller can throw a server error. Staff-verified changes and profile persistence across restart remain unverified. |
| Scheduling and attendance (SCH-01–06, LIFE-01–03, V5–V8) | The aggregate has guards for proposals, acceptance, reservation failure, confirmation, cancellation, rescheduling, completion, and no-show. A patient-overlap helper and a provisional 24-hour cutoff exist. The helper is unused by a booking flow. There is no availability/specialty check, matching reservation verification, cross-appointment locking, resource release, or atomic replacement booking. These operations have no patient or staff API. |

### Pending

- **Further appointment and staff APIs (§§9–10, 13).** Appointment lists and history, proposal responses, and authorized staff workflows remain pending.
- **Trained ML and clinical handoff (TRI-01–06).** The internal mock workflow and assessment persistence are verified. Approved clinical inputs and privacy checks for real inference, trained model integration, and the clinical escalation and handoff workflow remain pending.
- **Resource reservation integration (SCH, LIFE).** The aggregate and PostgreSQL adapter are verified. Booking coordination and conflict prevention across reservations remain pending.
- **Records and notifications (REC, NOT).** InsurancePolicy, Bill, LabReport, Notification, their access-controlled workflows, and reminder administration are pending.
- **Frontend and deployment (§§3, 13–14).** React, deployment CORS settings, controlled schema migrations, and production privacy and clinical readiness checks are pending.

### Inconsistencies with the requirements

- **Schema auto-update is still enabled by default.** The demo-data runner requires active `dev`. Hibernate schema auto-update remains in base configuration. [application.properties](src/main/resources/application.properties)
- **PAT-02 and booking safeguards.** A missing nested contact object can fail in the controller instead of being rejected as invalid input. The specification requires prevention of overlapping bookings, while current optimistic locking protects edits to one appointment row and the patient-overlap helper is unwired. [PatientProfileUpdateRequest.java](src/main/java/com/patientportal/presentation/dto/request/PatientProfileUpdateRequest.java) · [AppointmentValidationService.java](src/main/java/com/patientportal/domain/appointment/service/AppointmentValidationService.java)
- **Documentation naming.** The legacy workflow in AGENTS.md references PROJECT_SPECIFICATION.md, while its spec-driven workflow and the actual file use SPECIFICATION.md. [AGENTS.md](AGENTS.md)

### Review verification

Ran `mvn test` against a disposable local PostgreSQL 18.6 cluster using synthetic data. All five tests passed with zero skips. The suite covers appointment persistence and selected ownership and concurrency behavior. It does not establish end-to-end API, scheduling, clinical, or production readiness. This review changed only PROGRESS.md.

## Appointment PostgreSQL persistence

Implemented and verified on 2026-12-04.

- Switched the application's appointment storage to PostgreSQL behind the existing `AppointmentRepository` interface. Kept the in-memory implementation available for isolated tests.
- Added a separate `AppointmentJpaEntity`, Spring Data JPA repository, mapper, and PostgreSQL adapter. The adapter supports lookups by appointment ID, request reference, appointment number, and patient ID, as well as listing all appointments.
- Mapped appointment value objects with `@Embeddable` and collections with `@ElementCollection`. The relational mapping preserves incomplete drafts, null and empty collections, list order and duplicates, and nanosecond timestamp precision.
- Added the framework-independent `AppointmentState` record and `Appointment.restore` factory. They restore persisted state without replaying lifecycle transitions. Patient, reservation, and replacement appointment references remain identifiers.
- Wrapped appointment write use cases in transactions and added JPA optimistic locking to detect concurrent updates to the same appointment.

## Verification

Ran `mvn test` against a disposable PostgreSQL 18.6 instance using synthetic data. All five integration tests passed. They cover incomplete drafts and collections, invalid requests and reopening, proposals and terminal states, repository lookups and patient ownership, and a conflicting concurrent update.

The integration tests use a fresh schema in the PostgreSQL database specified by `APPOINTMENT_TEST_JDBC_URL`. Optional credentials can be supplied through `APPOINTMENT_TEST_DB_USER` and `APPOINTMENT_TEST_DB_PASSWORD`.

## Appointment persistence package layout

Moved the PostgreSQL appointment classes into `adapter`, `entity`, `mapper`, and `repository` packages to match patient persistence. Updated the imports and integration test wiring. All five PostgreSQL integration tests passed after the move.

## Migration scope

The appointment tables use the project's existing Hibernate schema configuration. The previous repository stored appointments only in the running application's memory, so the migration includes no historical data backfill. The appointment submission workflow, REST API, triage, and resource booking were outside the persistence migration.
