# Patient Portal Progress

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
| Appointment persistence and draft data (APT-01–03, §3) | PostgreSQL stores the full aggregate using relational columns and collection tables. Tests verify incomplete drafts, null and empty collections, order and duplicates, precise timestamps, historical states, ownership on lookup, and concurrent update rejection on the same appointment. The entity mapping declares uniqueness for request references and appointment numbers. |

### Partial

| Requirement | Implemented and remaining |
| --- | --- |
| Sessions, CSRF, logout, and access (AUTH-04–06) | Login, current-user lookup, CSRF token retrieval, and logout are wired. The configuration uses sessions, session fixation protection, and role checks. Login responses omit the password hash. No automatic refresh or revocation of existing sessions is wired for account status or role changes. Deployment cookie settings and HTTP acceptance tests for login, CSRF, logout, and access denials remain unverified. Staff and admin route rules exist without business endpoints. |
| Patient profile (PAT-01–03) | GET and PUT select the patient from the session. PUT validates contact fields and preserves name and email. When address or emergency contact is omitted, the nested DTO has no required-object constraint and the controller can throw a server error. Staff-verified changes are pending. Profile HTTP behavior and persistence across restart were inspected in source and were outside this test run. |
| Appointment requests (APT-04–06, V1–V4, V9–V11) | The service creates, reads, updates, submits, and reopens owned requests. The submission and correction acceptance criteria are verified. Patient-facing HTTP access, request tracking, and actual doctor availability remain pending. Previously persisted SUBMITTED requests are outside the completed increment. |
| Scheduling and attendance (SCH-01–06, LIFE-01–03, V5–V8) | The aggregate has guards for proposals, acceptance, reservation failure, confirmation, cancellation, rescheduling, completion, and no-show. A patient-overlap helper and a provisional 24-hour cutoff exist. The helper is unused by a booking flow. There is no availability/specialty check, matching reservation verification, cross-appointment locking, resource release, or atomic replacement booking. These operations have no patient or staff API. |

### Pending

- **Appointment and staff APIs (§§9–10, 13).** Add request status and history, proposal responses, and authorized staff workflows. Define appointment validation, access, not-found, and concurrency error responses.
- **AI triage (TRI-01–06).** The aggregate can enter and leave triage states. A separate TriageAssessment, mock engine, privacy-filtered inputs, output validation, audit records, escalation and clinical handoff are pending.
- **Resource reservations (SCH, LIFE).** A separate ResourceReservation and booking coordination are pending, including conflict prevention under concurrent bookings.
- **Records and notifications (REC, NOT).** InsurancePolicy, Bill, LabReport, Notification, their access-controlled workflows, and reminder administration are pending.
- **Frontend and deployment (§§3, 13–14).** React, deployment cookie and CORS settings, controlled schema migrations, and production privacy and clinical readiness checks are pending.

### Inconsistencies with the requirements

- **Local-only demo data and schema changes.** The startup runner has no development profile or opt-in and can seed demo accounts, including an administrator, with passwords supplied by the source. Base configuration enables Hibernate schema auto-update without a development profile. The database password uses an external placeholder. [PatientPortalApplication.java](src/main/java/com/patientportal/PatientPortalApplication.java) · [application.properties](src/main/resources/application.properties)
- **PAT-02 and booking safeguards.** A missing nested contact object can fail in the controller instead of being rejected as invalid input. The specification requires prevention of overlapping bookings, while current optimistic locking protects edits to one appointment row and the patient-overlap helper is unwired. [PatientProfileUpdateRequest.java](src/main/java/com/patientportal/presentation/dto/request/PatientProfileUpdateRequest.java) · [AppointmentValidationService.java](src/main/java/com/patientportal/domain/appointment/service/AppointmentValidationService.java)
- **Documentation and test evidence.** The legacy workflow in AGENTS.md references PROJECT_SPECIFICATION.md, while its spec-driven workflow and the actual file use SPECIFICATION.md. The specification's reported manual login/profile testing was not reproduced by this review. The current repository suite contains appointment persistence tests, with no automated auth or profile API tests. [AGENTS.md](AGENTS.md) · [PostgresAppointmentRepositoryTest.java](src/test/java/com/patientportal/infrastructure/persistence/postgres/appointment/PostgresAppointmentRepositoryTest.java)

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
