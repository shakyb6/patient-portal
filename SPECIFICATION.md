# Patient Portal — Project Specification

Version: 1.0 | Baseline: 2026-12-04

## 1. Purpose and scope

Provide a secure portal for established clinic patients to manage appointment requests, view their information and receive updates. The system sends appointment proposals directly to patients. Office staff monitor appointments and triage results and coordinate booking operations. Administrators manage authorized administrative settings. A trained supervised machine learning (ML) model provides an urgency score for eligible consultation and follow-up requests. Planned service bookings bypass ML. System scheduling applies across visit types.

This is a living requirements baseline. MUST denotes a required behavior. Planned functionality is not a claim of implementation. AGENTS.md governs coding conventions; PROGRESS.md records verified progress; CURRENT_TASK.md defines the approved implementation increment. Resolve conflicting or ambiguous requirements with the project owner before changing code.

## 2. Actors and permissions

| Actor | Responsibilities |
|---|---|
| Patient | Access own profile, submit requests, respond to proposals, manage eligible appointments, view own records and notifications |
| Office staff | Monitor appointments and triage results within authorized duties, coordinate resources, manage appointments, verify requested record changes |
| Administrator | Authorized administrative operations, including reminder settings |
| Clinical staff | Receive clinical referrals through an approved handoff; separate portal login is not in initial scope |

Doctors, nurses, rooms and facilities are scheduling resources. Their existence does not imply portal accounts. Enforce role permissions and object-level ownership on the server; never trust a patient ID supplied by the client as proof of ownership.

## 3. Architecture and technology constraints

- The backend uses Java 21, Maven, Spring Boot, Spring Security, PostgreSQL, and Spring Data JPA/Hibernate. The frontend uses React, Vite, TypeScript, React Router, Axios, Context API, and Bootstrap.
- DDD-inspired layered architecture: domain, application, infrastructure, presentation, with configuration for wiring.
- Domain models MUST remain framework-independent. Business invariants and lifecycle transitions belong in domain models or domain services. Application services orchestrate use cases and transactions. Controllers use DTOs and delegate business operations.
- Domain repository interfaces are implemented by infrastructure adapters. Separate JPA entities, embeddables and mappers from domain models. Reference other aggregates by ID.
- Keep Appointment as one aggregate; do not split it merely because of class size or table count. AppointmentProposal is a value object. Do not add unnecessary abstractions or rewrite working code without approval.
- PostgreSQL is normal application persistence; in-memory repositories may support isolated tests. Use relational columns, @Embeddable and @ElementCollection for Appointment; preserve null versus empty collections, ordering, duplicates and historical state. Restore persisted aggregates without replaying business transitions.
- Use transactional write use cases and optimistic locking for appointment updates. Resource allocation needs additional concurrency protection across appointments. Use database uniqueness constraints for assigned references and numbers.
- Local schema auto-update is development-only; plan controlled migrations before deployment. Keep credentials outside source control and use synthetic test data.
- Preserve the stored visit type and keep information confirmation separate from ML consent. Distinguish unanswered and declined ML consent for symptom-based requests from inapplicable consent for planned services. Preserve optional symptoms, symptom duration, and clinical context when supplied for a planned service, using the existing appointment models and mappings. Preserve absent values, null and empty collections, and historical data. Persist routing status, applicable service eligibility decisions, timestamps, and clinical referral history so a planned service bypass can be distinguished from a pending or failed assessment. A bypass creates no model result or placeholder urgency score. ML assessments retain their own appointment-linked result and audit history. Scheduling persists its system-determined duration, resources, and proposed or reserved slot through the existing appointment and reservation boundaries. Any later schema change or historical migration requires approval.

## 4. Aggregate boundaries

| Aggregate | Responsibility |
|---|---|
| Patient | Established patient identity and profile |
| UserAccount | Credentials, account status, holder identity and roles |
| Staff | Staff identity, type and active status |
| Appointment | Request intake, validation state, proposal and booking lifecycle |
| TriageAssessment | Urgency assessment, outcome and audit history |
| ResourceReservation | Resource allocation, availability and reservation lifecycle |
| Facility | Facility identity, name and active status |
| Room | Room identity, name, active status and facility ID |
| WorkingSchedule | Immutable weekly working periods for one typed resource reference |
| InsurancePolicy | Patient insurance information and verified changes |
| Bill | Read-only patient billing information |
| LabReport | Read-only patient laboratory information |
| Notification | Patient-facing updates and reminders |

Verify implementation status against source and tests. Application services coordinate cross-aggregate operations. Appointment references other aggregates by ID.

`Facility`, `Room`, and `WorkingSchedule` are separate domain models under `com.patientportal.domain.resource`. They each have a domain repository interface in that package. A room references its facility by ID, and a working schedule references its resource by type and ID. Staff remains the source of clinician identity, type, and active status. ResourceReservation owns the allocation and release lifecycle using resource types and IDs.

## 5. Identity and access (AUTH)

- AUTH-01: Only established patients and authorized existing staff may receive accounts. No public self-registration.
- AUTH-02: Provisioning verifies holder existence, matching email and account uniqueness; staff must be eligible and active. Roles: PATIENT, OFFICE_STAFF, ADMIN. Doctor/nurse portal roles are excluded initially.
- AUTH-03: Store BCrypt password hashes, never plaintext passwords. Account states ACTIVE, LOCKED, DISABLED; only active eligible accounts may authenticate.
- **AUTH-04 — Access tokens.** Use Spring Security's built-in OAuth2 Resource Server support to authenticate a stateless API. Accept access tokens only in the `Authorization: Bearer` header. Require an HS256 signature, the expected issuer and audience, the account ID as the subject, and both `iat` and `exp`. Reject future issuance and require a positive lifetime of at most 900 seconds. Login issues tokens for 900 seconds, and validation rejects them at the exact expiration instant.
  - Load the HS256 signing key from external configuration. Require at least 32 randomly generated bytes. Fail startup if the key is missing, malformed, or too short. Use HTTPS in deployment. Keep keys and tokens out of source control and logs, and keep passwords, hashes, contact information, and clinical data out of token claims.
  - The API creates no authentication session or authentication cookie and accepts no token from cookies or URL parameters. Scope the CSRF exemption to the bearer-only API. Keep CSRF protection on any cookie-authenticated endpoints.
  - Use the existing account and holder records. The API uses stateless access tokens and leaves refresh tokens, server-side token storage, revocation lists, database schema additions, and custom JWT filters out of scope. Keep JWT and Spring Security details outside the domain models.
  - After sign-in and the selected portal's role check succeed, React stores only the access token in tab-scoped `sessionStorage`. On startup, validate an unexpired stored token through `GET /api/auth/me` and use the roles returned by the API. Wait for that check before rendering protected routes or redirecting to sign-in. If the check has a temporary failure, keep protected routes gated and offer a retry or sign-out.
- **AUTH-05 — Account checks and logout.** On each protected request, load the account by the verified token subject. Check current account status and holder eligibility. Build the existing `AuthenticatedUser` from the stored holder identity and current roles. Locked, disabled, or removed accounts and ineligible holders lose access on the next request. Role changes take effect on the next request.
  - Client logout, token expiry, and HTTP 401 for the current token clear the token from memory and `sessionStorage`. HTTP 403 preserves the session and reports denied access. A copied token can remain usable until expiration while the account and holder remain eligible. Users sign in again after expiration.
- **AUTH-06 — Authorization.** Patient access is restricted to own records. Staff/admin access is limited to authorized duties. Preserve existing route roles and service-level ownership checks and their responses. Return HTTP 401 for missing or invalid authentication and HTTP 403 for an authenticated user lacking the required route role. Never expose password hashes or sensitive internal errors.

The target API keeps `POST /api/auth/login` and `GET /api/auth/me`. Login keeps the existing email, BCrypt password, account status, and holder eligibility checks. Successful login returns HTTP 200 with `accessToken`, `tokenType` set to `Bearer`, and `expiresIn` set to `900`. Invalid credentials or ineligible accounts return HTTP 401. Retire `GET /api/auth/csrf` and `POST /api/auth/logout` during the migration. Patient routes remain under `/api/patient/**`, staff routes under `/api/staff/**`, and admin routes under `/api/admin/**`. Verify actual security configuration before extending routes.

Acceptance requires eligible login with a usable 15-minute access token, rejection of invalid credentials and invalid or expired tokens, and denial after account or holder eligibility changes. Verify current role checks and cross-patient denial. Verify that login and protected requests create no authentication session or cookie, header-authenticated writes need no CSRF token, the legacy endpoints are retired, and invalid signing-key configuration fails at startup. See [CURRENT_TASK.md](CURRENT_TASK.md) for the acceptance checklist.

**Verified on 2026-12-08.** All 14 JWT acceptance cases, 4 demo-profile cases, and 17 appointment PostgreSQL integration cases passed, with zero failures or skips. The JWT suite exercises the actual Spring Security chain with mocked account and holder repositories. Demo patient, staff, and account seeding requires `dev` in Spring's active profiles. A fallback default profile does not enable seeding. The profile tests use mocked initializers. [Verification details](PROGRESS.md)

## 6. Patient profile (PAT)

- PAT-01: Patient can view own identity, contact information, address and emergency contact.
- PAT-02: Validate contact updates. Patient identity is not freely editable through contact update operations.
- PAT-03: Support requested profile changes and staff verification where required by clinic policy.

Existing baseline: GET and PUT /api/patient/profile, direct contact updates. Staff approval workflow is not implemented/verified; determine which fields require approval before changing the existing behavior.

Acceptance: patient sees only own profile; invalid contact data rejected; valid changes persist across restart; protected identity fields cannot be overwritten.

## 7. Appointment request (APT)

- APT-01: Patient creates and saves an incomplete draft. Draft fields may be unanswered; unanswered collections differ from explicitly empty collections.
- APT-02: Intake includes visit type and reason. CONSULTATION and FOLLOW_UP use symptom and clinical intake. For LAB, IMMUNIZATION, and PROCEDURE, symptoms, symptom duration, and clinical context are optional alongside applicable service-booking data. Validate and preserve the optional data when provided. Clinical context includes age, pregnancy, chronic conditions, medication status/list, and allergies.
- APT-03: Preferences include doctor, facility, date and time window. Record information confirmation for every visit type. Request and apply ML triage consent only for CONSULTATION and FOLLOW_UP. Planned services never use the ML consent field, even if an existing client sends a value. Treat any patient-supplied resource information as intake. The scheduling system determines the required resources.
- APT-04: Submission assigns a unique request reference; retain it on correction/resubmission. Patient can track own request status.
- APT-05: Collect internal and external validation errors. Valid submissions become VALIDATED and follow the visit-type routing in §8. Invalid submissions become INVALID with persisted errors and cannot enter ML triage or booking. Invalid requests can reopen as drafts and be corrected. Approved clinical escalation and emergency guidance remain available for symptom-based requests independently of ML consent or booking validation.
- APT-06: Only the owner may edit, submit or reopen a request, and only in permitted states. Verify active account eligibility at submission.

### 7.1 Validation rules

| ID | Rule | Stage |
|---|---|---|
| V1 | Established patient and active eligible account | Submission |
| V2 | Mandatory intake and valid patient email/phone | Submission |
| V3 | Preferred date/time is future and within booking window | Submission |
| V4 | Clinic working days/hours; actual doctor availability | Submission / scheduling |
| V5 | Required resources available for full slot; no double booking | Scheduling / confirmation |
| V6 | Suitable specialty/facility | Scheduling |
| V7 | No overlapping confirmed patient appointments | Scheduling / confirmation |
| V8 | Confirmed appointment modification before cutoff | Cancellation / rescheduling |
| V9 | For CONSULTATION and FOLLOW_UP, apply the existing symptom and clinical-intake checks. For planned services, check approved service eligibility and validate any supplied optional symptom or clinical data using applicable field and consistency rules. Missing optional fields alone do not cause a validation failure. | Submission / scheduling |
| V10 | Information confirmation is required for every visit type. Only CONSULTATION and FOLLOW_UP can enter ML triage and require affirmative ML consent at entry. Planned service validation and allocation are independent of any ML consent value. | Submission / ML entry |
| V11 | Legal lifecycle transition | Every operation |

Current provisional clinic policy: Monday–Saturday, 09:00–17:00, maximum 90 days ahead, cancellation cutoff 24 hours. These are existing development defaults, not confirmed production policy. Holiday calendars, specialty rules and individual availability remain pending. Existing phone validation assumes 10 digits; confirm regional policy before production.

Validate common intake and contact details for every visit type. For planned services, validate the applicable service-booking details against approved eligibility rules. A patient selecting a resource is not a prerequisite for submission. Validate the final duration, resource selection, and full-slot availability at scheduling and confirmation.

Acceptance: incomplete drafts persist; valid submission reaches VALIDATED; invalid submission returns all applicable errors and persists INVALID; corrected request retains its reference; unauthorized access is rejected; invalid requests cannot enter ML triage or booking. All visit types require information confirmation. For each planned service, omitted optional clinical data does not block a valid booking. Valid supplied data survives save and reload, and invalid supplied data returns applicable validation errors. Neither supplied clinical data nor a consent value changes the planned-service route.

### 7.2 Appointment lifecycle

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> SUBMITTED
    SUBMITTED --> VALIDATED
    SUBMITTED --> INVALID
    INVALID --> DRAFT
    VALIDATED --> UNDER_TRIAGE: symptom-based visit with ML consent
    VALIDATED --> AWAITING_PROPOSAL: eligible planned service
    VALIDATED --> REFERRED_TO_CLINICAL_STAFF: symptom-based clinical escalation
    UNDER_TRIAGE --> TRIAGE_PENDING
    TRIAGE_PENDING --> UNDER_TRIAGE
    UNDER_TRIAGE --> REFERRED_TO_CLINICAL_STAFF
    UNDER_TRIAGE --> AWAITING_PROPOSAL
    AWAITING_PROPOSAL --> REFERRED_TO_CLINICAL_STAFF: urgent search finds no same-day slot
    AWAITING_PROPOSAL --> AWAITING_PATIENT_RESPONSE: system submits proposal to patient
    AWAITING_PATIENT_RESPONSE --> PROPOSAL_ACCEPTED
    AWAITING_PATIENT_RESPONSE --> PROPOSAL_REJECTED
    AWAITING_PATIENT_RESPONSE --> AWAITING_PROPOSAL: temporary hold expires
    PROPOSAL_REJECTED --> AWAITING_PROPOSAL
    PROPOSAL_ACCEPTED --> AWAITING_PROPOSAL: reservation failed
    PROPOSAL_ACCEPTED --> CONFIRMED
    CONFIRMED --> CANCELLED
    CONFIRMED --> RESCHEDULED
    CONFIRMED --> COMPLETED
    CONFIRMED --> NO_SHOW
```

The diagram defines target routing. Eligible planned services proceed to system allocation and skip UNDER_TRIAGE and TRIAGE_PENDING. AWAITING_PROPOSAL means the appointment is ready for system scheduling. When the system submits a proposal, the next action belongs to the patient. Missing or declined consent blocks ML entry for symptom-based visits. The clinic must approve their non-ML path and how referred requests are resolved. Urgency bands are separate from appointment statuses. Preserve timestamps and reject illegal transitions. Terminal states are CANCELLED, RESCHEDULED, COMPLETED and NO_SHOW.

## 8. ML triage and clinical escalation (TRI)

- TRI-01: Only validated CONSULTATION and FOLLOW_UP requests with affirmative ML consent may enter ML triage. LAB, IMMUNIZATION, and PROCEDURE bypass ML and proceed to system allocation after applicable validation and eligibility checks, including when optional clinical data is present. Create a separate TriageAssessment linked by appointment ID for ML assessments. Keep its state, result, and audit metadata independent of Appointment.
- TRI-02: Use a dedicated triage input DTO containing only necessary clinical information from the domain aggregate. Do not send names, email, phone, addresses, insurance, patient IDs or unrelated demographic attributes to the model. Free-text input must also be checked for identifying information. Use an approved provider and privacy controls before processing real patient data.
- TRI-03: Use a trained supervised ML model based on labeled urgency outcomes. Large language models (LLMs) and generative AI are excluded from the triage workflow. The model returns exactly one output field, an integer urgency score from 0 through 100. The system derives the urgency band and applies its approved routing policy. The visit type comes from intake, and the scheduling system determines resources, duration, and slots. Authorized office staff may monitor scores and bands in staff views. Keep both scores and bands out of patient-facing responses, screens, notifications, and messages. Retain only approved audit data.
- TRI-04: Model failure or malformed output sends the request to pending review. Validate outputs and audit model/version, decision and timestamps. Use a mock scoring engine before integrating the trained supervised model.
- TRI-05: Clinical escalation and referral for symptom-based requests must be available independently of ML consent, availability, and score. Apply the mandatory emergency safety override in TRI-07 when serious symptoms are reported. Clinical review and validation are required before operational use.
- TRI-06: The model's role is limited to urgency scoring. Diagnosis, prescribing, booking confirmation, and clinical judgment remain outside its responsibilities. Clinical referral represents a handoff for further review.

### TRI-07 — Mandatory Emergency Safety Override (T5)

Serious symptoms that meet the approved emergency warning criteria must always trigger both immediate emergency guidance and referral to clinical staff. Examples for clinical review include chest pain, difficulty breathing, signs of stroke, and severe bleeding.

- Evaluate reported warning signs independently of the ML triage engine and before automated scheduling. The override applies regardless of the ML score or band, whether consent is granted, declined, or unanswered, and whether the model is available, fails, or returns no result. Booking validation errors must never suppress emergency guidance or referral.
- Give the patient immediate guidance to seek emergency medical assistance without waiting for an appointment or a staff response. Route the request to `REFERRED_TO_CLINICAL_STAFF` with the safety referral reason.
- Block automated slot allocation, proposal creation, temporary holds, and booking confirmation while the override applies. A score, staff triage retry, or patient request for an alternative slot must never return an overridden request to automatic scheduling.
- Persist an audit event linked to the appointment with the decision timestamp, safety decision, coded referral reason, and the identifier or version of the warning criterion that triggered it. Record the referral and when guidance was presented. Limit access to authorized staff and retain only approved audit data. The audit record must be available even when no ML assessment exists.
- Obtain clinical approval for warning criteria and guidance before operational use.

**Acceptance:** The same warning signs produce immediate guidance and referral with a low score, without consent, and when the model is unavailable or returns no result. In each case, automated scheduling stays blocked and the audit record is available without an ML assessment.

**Implementation status:** Pending.

**Original business requirement:** T5.


| Score | Band | Proposed action |
|---|---|---|
| 0–30 | ROUTINE | Standard scheduling |
| 31–60 | SOON | Earliest suitable scheduling |
| 61–80 | URGENT | Same-day if clinically appropriate and available; otherwise clinical referral |
| 81–100 | EMERGENCY | Emergency guidance and clinical referral |

These bands are project design proposals, not validated medical thresholds. Clinical governance must approve thresholds, escalation rules, model performance and fallback behavior before use with real patients.

Acceptance: planned service bookings never invoke the model; invalid or non-consenting requests never invoke the model; eligible symptom-based requests receive a score-only model result; the system derives the band; malformed or failed responses remain pending review; symptom-based referrals can proceed without an ML score or consent. Routing, applicable eligibility decisions, referrals, and assessment audit records persist.

## 9. Scheduling, proposals and reservations (SCH)

- SCH-01: For every visit type, the scheduling system determines required resources, selects eligible resource instances, determines slot duration, and allocates slots from clinic rules, visit requirements, availability, and patient preferences. Check applicable eligibility for planned services before allocation. Apply approved triage priority where available. A planned service booking needs no urgency score to schedule. Patient preferences are not guaranteed bookings.
- SCH-02: `ResourceReservation` owns temporary holds, confirmed reservations, releases, and expiries. Doctors, nurses, and rooms are exclusive across overlapping slots. Facilities are shared and still require active status and schedule coverage. Live holds also prevent overlapping offers for the same patient. Use PostgreSQL transaction-scoped advisory locks with the patient first and sorted, deduplicated exclusive resource keys second, plus optimistic versions and client revision checks.
- SCH-03: The system writes the selected `AppointmentProposal` and its matching hold in one transaction and advances the request directly to `AWAITING_PATIENT_RESPONSE`. Office staff can monitor request and proposal status. The deadline is the earlier of the slot start and the server time plus `portal.appointments.hold-duration` (ISO-8601 duration, default `PT30M`). Each new hold saves its deadline. Candidate contention can retry in a fresh transaction while reusing the triage score from the same request.
- SCH-04: A hold stops blocking availability at its exact deadline. Bounded, scheduled cleanup marks it `EXPIRED` and returns the matching pending request to `AWAITING_PROPOSAL`. The owner can ask for a fresh proposal through the existing alternative action. Accepting or rejecting an expired offer returns HTTP 409 after the expiry and reset commit. Rejecting a live offer releases its hold. Patient proposal responses expose the deadline so the portal can stop offering acceptance when it expires.
- SCH-05: Confirmation promotes the matching live hold in place and saves the booked appointment and confirmation alert atomically. Assign a unique appointment number and confirmation timestamp. An ordinary booking conflict releases the live hold and returns the request to `AWAITING_PROPOSAL` before HTTP 409. Historical proposals with no hold retain reservation creation on acceptance and honor competing live holds. Existing confirmed and released rows retain their original semantics.
- SCH-06: Patient can view own upcoming and historical appointments, request status and confirmed details.

Acceptance: system rules determine the resources, duration, and slot for every visit type; a bypass request can schedule without a model result; incompatible or unavailable resources are rejected; eligible generated proposals reach the patient automatically; patient-facing surfaces omit triage scores and bands; adjacent non-overlapping slots are allowed; concurrent conflicting bookings cannot both succeed; acceptance alone does not confirm; a confirmed appointment has a matching reservation and unique number.

### Resource catalog and working schedules

- Facilities and rooms each have a stable ID, a nonblank name, and an active status. A room belongs to one facility. Deactivation preserves the original identity and facility link.
- Doctor and nurse schedules use the existing staff ID and derive the resource type from `StaffType`. Office staff and administrators are ineligible for clinical working schedules. Facility and room schedules use their respective catalog IDs. `ResourceReference` pairs the existing `ResourceType` with the ID so equal IDs from different resource types remain distinct.
- One working schedule is identified by each typed resource reference. It holds immutable weekly periods with a day of the week and local start and end times. Each period must end after it starts on the same day. Split shifts and adjacent periods are allowed. Same-day overlaps and duplicates are rejected. A configured empty schedule represents no working periods and is distinct from a missing schedule.
- The catalog and working schedule repositories have PostgreSQL adapters. Scheduling checks full-slot coverage and active reservations. Doctors, nurses, and rooms are exclusive. Facilities are shared and still require schedule coverage. Resource management APIs and booking coordination remain pending. [PROGRESS.md](PROGRESS.md)

## 10. Cancellation, rescheduling and attendance (LIFE)

- LIFE-01: Eligible confirmed appointments may be cancelled before cutoff with a reason; release associated reservation and preserve history.
- LIFE-02: Rescheduling requires an owned replacement proposal of the same visit type in a non-overlapping slot. Acquire the union of both allocations under the patient lock. Confirm the replacement, release the original reservation, link both appointments, and record the alert in one transaction. An expired replacement returns HTTP 409 after its expiry commits and leaves the original booking intact.
- LIFE-03: Authorized staff mark completed or no-show only when timing and attendance rules allow. Do not automatically infer attendance from elapsed time.

Acceptance: cutoff enforced; terminal states cannot be edited as drafts; cancellation releases resources; failed rescheduling does not lose original booking; historical records remain accessible.

## 11. Insurance, billing and lab reports (REC)

- REC-01: Patient can view own insurance information and request changes; authorized staff verify changes before approval. Exact policy fields and approval states require specification.
- REC-02: Patient can view own bills and lab reports read-only. Do not expose other patients' records.
- REC-03: Online payment, report downloads and clinical interpretation are outside initial scope.

Acceptance: ownership enforced; patient cannot alter bill or lab report; insurance changes follow approved verification process.

## 12. Notifications and administration (NOT)

- NOT-01: Patients receive an in-portal reminder X calendar days before the booked date of a confirmed appointment, lab test, or immunization. Lab tests and immunizations use the confirmed `LAB` and `IMMUNIZATION` bookings. The job runs hourly and evaluates the exact due date using the clinic's local clock. It skips missed dates and bookings confirmed after their due date. PostgreSQL limits generation to one reminder per booking across repeated runs and concurrent instances. Cancelled and replaced bookings are ineligible for new reminders. A confirmed replacement has its own reminder eligibility.
- NOT-02: Patients see only their own in-portal notifications. Show appointment-change alerts for successful confirmation, cancellation, and rescheduling. Show insurance alerts when office staff record `VERIFIED` or `REJECTED`. Omit sensitive clinical and insurance details.
- NOT-03: Only authorized administrators can read and update the shared X-day reminder setting in PostgreSQL. X is an integer from 1 to 90. The setting starts unset, and scheduled reminders begin after an administrator saves X. A changed setting applies on the next scheduled run.
- Scope: Use one `Notification` aggregate for reminders and alerts. Email, messaging, medication refill reminders, payment notifications and payments are outside the MVP.

Acceptance: the configured X applies to all three reminder cases. Repeated and concurrent processing produces one reminder per eligible booking. Committed appointment changes and insurance decisions produce owner-only alerts. Verify stale bookings, rolled-back changes, role boundaries, and patient isolation.

## 13. API and frontend requirements

Use request/response DTOs, input validation, consistent error responses and the authenticated principal for identity. Do not serialize persistence entities directly. Map validation, access, not-found and concurrency errors appropriately. Define exact API contracts in CURRENT_TASK.md before implementation. The patient appointment API supports creating, reading, editing, submitting, and reopening an owned request under `/api/patient/appointments`. Submission returns the saved appointment state and applicable field errors. Patient appointment responses expose the appointment status and any proposal awaiting the patient's response. Triage scores and bands are restricted to authorized staff views. The React client sends the access token in the `Authorization: Bearer` header, discards it on logout, and returns to sign-in when it expires. Configure CORS for the approved deployment topology. Do not weaken security to simplify frontend integration.

## 14. Quality, privacy and testing

- Unit tests for domain invariants, status transitions and validation; application tests for ownership and orchestration; PostgreSQL integration tests for mapping, transactions and concurrency; API tests for authentication and authorization.
- Verify round trips for incomplete drafts, invalid requests, proposals and terminal states; preserve null/empty values, order, duplicates and timestamps.
- Never log passwords, access tokens, signing keys or unnecessary clinical data. Restrict access to sensitive records and audit data. Define retention, backup, encryption, audit and applicable healthcare/privacy compliance before production.
- Use synthetic data and disposable test databases. Do not run destructive operations on real databases. Do not commit secrets.
- A feature is complete only when its approved acceptance criteria pass, relevant tests pass and limitations are documented. No claim of clinical or production readiness based solely on software tests.

### Deferred production security improvements

- Verify HTTPS at the deployment boundary, external secret generation and storage, signing-key rotation, and redaction of credentials and bearer tokens in deployment logs.
- Verify login and protected requests end to end against PostgreSQL with synthetic account and holder data. The existing JWT tests use mocked repositories.
- Keep the dev profile disabled in production. Move Hibernate schema auto-update out of the base configuration and use controlled database migrations before deployment.

## 15. Implementation baseline and sequence

See PROGRESS.md for verification details and test results.

| Area | Reported status |
|---|---|
| Patient, Staff, UserAccount domain and provisioning | Implemented |
| Authentication | Stateless HS256 access-token authentication is implemented. The JWT acceptance suite verifies exact expiry, HTTP 401 and 403, current account and role checks, and patient ownership. Production hardening is tracked in §14. |
| Patient profile read/contact update | Implemented and manually tested |
| Patient, Staff, UserAccount PostgreSQL adapters | Implementation previously guided; verify local completion/tests |
| Appointment domain, value objects, validator, scheduling policy | Implemented |
| Appointment request application service | Implemented and verified. Validation saves field errors for invalid requests and keeps the original reference on correction. Valid requests follow visit-type routing. |
| Appointment PostgreSQL persistence | Implemented and verified, including proposal round trips. |
| Patient appointment request API | Implemented for owned requests, including an owner-only list of drafts and submitted requests. Patient responses expose applicable proposals and booking details. |
| Visit-type routing, consent, and system scheduling | Conditional validation, planned-service bypass, visit-type resource and duration rules, slot generation, and urgency routing are implemented. Detailed service eligibility remains pending. |
| Resource catalog and working schedules | Implemented under `domain.resource`, with PostgreSQL adapters and availability checks. |
| Automatic proposal submission | Implemented. Eligible requests with a suitable slot advance to `AWAITING_PATIENT_RESPONSE` with a temporary hold and a deadline visible to the owner. |
| Triage and resource reservations | Mock triage and PostgreSQL persistence are implemented. PostgreSQL locks coordinate hold creation, expiry, and atomic confirmation. Trained ML and clinical handoff remain pending. |
| Appointment lifecycle and history | Patient proposal acceptance, rejection, alternatives, cancellation, atomic rescheduling, upcoming appointments, and history are implemented. Authorized staff can record completion and no-show. |
| Staff appointment monitoring | Office staff and administrators can view status counts, search and filter submitted appointments, review triage results, and retry eligible pending assessments. Current drafts remain private to their owners. |
| Insurance, bills, and lab reports | Patient submissions and manual insurance verification are implemented. Patients have read-only access to their own bills and lab reports. |
| In-portal reminders and alerts | Implemented and verified. Administrators configure X. Patients can view their scheduled reminders and committed appointment and insurance alerts. |
| React frontend | Implemented for patients, office staff, and administrators. Patients can manage appointments, view and update contact details, submit insurance, and view bills, lab reports, and notifications. Office staff can monitor appointments and triage, record attendance, and review insurance. Administrators can configure reminder lead time and monitor appointments. |

Recommended next increments:

1. Define planned-service eligibility, clinical escalation, audit, and data migration decisions that remain open.
2. Integrate the trained supervised scoring model after clinical validation, privacy review, and approval.

This sequence is adjustable with owner approval.

## 16. Out of scope for initial release

Public self-registration, online payments, medication refills, chat/messaging, email delivery, document downloads, localization, full EMR/clinical workflows, separate doctor/nurse portal, AI diagnosis or treatment recommendations. Do not introduce additional architectural frameworks without approval.

## 17. Lightweight spec-driven development

1. Read AGENTS.md, SPECIFICATION.md, PROGRESS.md and CURRENT_TASK.md.
2. Inspect source and identify gaps against the current feature requirements.
3. Propose a small implementation plan and acceptance tests; wait for approval.
4. Implement only approved scope, preserving existing behavior and aggregate boundaries.
5. Run relevant tests and report changes, assumptions, failures and limitations.
6. Update PROGRESS.md only with verified results; review and commit changes.

Open decisions must not be silently invented: original business requirements reconciliation, profile approval scope, clinic calendar/time zone and cutoff policy, the path for declined or unanswered ML consent, planned-service eligibility rules, clinical escalation and referral workflow, routing and referral audit requirements, schedule exceptions and location-specific staff hours, supervised model training and clinical validation, insurance/record schemas, and production privacy/security requirements.
