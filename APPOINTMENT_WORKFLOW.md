# Patient Portal appointment workflow

An appointment begins as a patient-owned draft. Submission validates it and decides whether it needs triage. The scheduler can then offer a slot backed by a temporary hold. Patient acceptance converts that hold into a confirmed reservation. Cancellation, rescheduling, and attendance act on the confirmed booking.

## 1. How the layers fit together

```mermaid
flowchart LR
    UI["React page and form"] --> API["Axios request with JWT"]
    API --> CTRL["Spring Security and REST controller"]
    CTRL --> APP["Application service"]
    APP --> DOMAIN["Domain rules and state changes"]
    APP --> REPO["Domain repository interface"]
    REPO --> PG["PostgreSQL adapter, mapper, and JPA"]
    PG --> DB[("PostgreSQL")]
    CTRL --> DTO["Response DTO returned to React"]
```

| Layer | Main classes and why they are needed |
| --- | --- |
| React | `AppointmentRequestsPage` lists requests and creates drafts. `AppointmentRequestPage` coordinates saving, submitting, and responding. `AppointmentDraftForm` collects inputs. `AppointmentRequestDetails` displays errors, proposals, and booking details. `BookingActions` handles cancellation and rescheduling. `AppointmentBookingsPage` shows upcoming appointments and history. `appointmentRequests.ts` centralizes HTTP calls. [Patient appointment components](frontend/src/appointments) |
| Staff React | `StaffDashboardPage` displays counts and search results. `StaffAppointmentDetailPage` loads appointment and triage details, then uses `staffResources.ts` to retry triage or record attendance with the displayed revision. [Staff components](frontend/src/staff) |
| Presentation | `SecurityConfig` applies route-level roles and Spring Security resolves the JWT to the current `AuthenticatedUser`. `PatientAppointmentController` and `StaffAppointmentController` translate HTTP into application calls. `AppointmentDraftFields.toCommand()` converts draft JSON into the application command. `PatientAppointmentResponses` and `StaffAppointmentResponse` shape the data each audience receives. [Controllers](src/main/java/com/patientportal/presentation/controller) · [Draft DTO](src/main/java/com/patientportal/presentation/dto/AppointmentDraftFields.java) |
| Application | `AppointmentRequestService`, `AppointmentTriageService`, `AutomaticAppointmentProposalService`, `AppointmentBookingService`, and `AppointmentLifecycleService` coordinate the steps in each use case. They call domain rules and repositories within transaction boundaries. [Appointment services](src/main/java/com/patientportal/application/appointment) · [Triage service](src/main/java/com/patientportal/application/triage/AppointmentTriageService.java) |
| Domain | `Appointment` owns the appointment state transitions. It holds value objects such as `AppointmentIntake`, `ClinicalContext`, `AppointmentPreferences`, `TriageConsent`, and `AppointmentProposal`. `TriageAssessment` and `ResourceReservation` are separate aggregates linked by appointment ID. Each has its own lifecycle. [Appointment aggregate](src/main/java/com/patientportal/domain/appointment/model/Appointment.java) · [Triage assessment](src/main/java/com/patientportal/domain/triage/model/TriageAssessment.java) · [Resource reservation](src/main/java/com/patientportal/domain/reservation/model/ResourceReservation.java) |

## 2. Draft creation, submission, and validation

1. **Create.** `AppointmentRequestsPage` calls `POST /api/patient/appointments`. `PatientAppointmentController.createDraft()` delegates to `AppointmentRequestService.createDraft()`. The service takes the patient ID from the authenticated user, calls `Appointment.createDraft()`, and saves the new record as `DRAFT`. React opens its detail page.
2. **Save.** `AppointmentRequestPage` sends `PUT /api/patient/appointments/{id}` through `appointmentRequests.save()`. The controller converts `AppointmentDraftFields` to `UpdateAppointmentDraftCommand`. `AppointmentRequestService.updateDraft()` checks access and calls `Appointment.updateDraft()`. Incomplete drafts can be saved. A patient can also delete an eligible draft using `DELETE /api/patient/appointments/{id}` with the current revision.
3. **Submit.** React saves the latest form values first, then calls `POST /api/patient/appointments/{id}/submit`. `PatientAppointmentController.submitRequest()` wraps the call in `CandidateRetries.run()`. The application service verifies ownership and the active account, screens for emergency warnings, then calls `Appointment.submit()` to enter `SUBMITTED`, record the submission time, and assign a `REQ-…` reference if needed.
4. **Validate.** `Appointment.validateRequest()` delegates to `AppointmentValidator.validate()` for visit type, reason, clinical fields, medication consistency, preferences, and confirmation of the submitted information. `AppointmentValidationService.validate()` checks patient/contact records, the booking horizon, and clinic hours. Patient overlap is checked later once a concrete slot exists.
5. **Persist the outcome.** Ordinary validation errors produce `INVALID` and are saved with the request. React displays the errors. `POST .../{id}/reopen` calls `reopenDraft()` to move the same request back to `DRAFT` with its original reference. A valid request reaches `VALIDATED` and routing continues during the submission call. `SUBMITTED` and `VALIDATED` can therefore be intermediate steps within one HTTP request.

[React submit sequence](frontend/src/appointments/AppointmentRequestPage.tsx) · [Patient controller](src/main/java/com/patientportal/presentation/controller/PatientAppointmentController.java) · [Request service](src/main/java/com/patientportal/application/appointment/AppointmentRequestService.java) · [Internal validator](src/main/java/com/patientportal/domain/appointment/validation/AppointmentValidator.java) · [External validator](src/main/java/com/patientportal/domain/appointment/service/AppointmentValidationService.java)

## 3. Emergency screening, consent, and scoring

```mermaid
flowchart TD
    D["DRAFT"] --> S["Submit"]
    S --> T{"Demo T5 match?"}
    T -->|Yes| R["REFERRED_TO_CLINICAL_STAFF"]
    T -->|No| V{"Validation passes?"}
    V -->|No| I["INVALID"]
    I -->|Reopen| D
    V -->|Yes| A["VALIDATED"]
    A -->|Planned service| P["Search for a proposal"]
    A -->|Consent unanswered| W["Remains VALIDATED"]
    A -->|Consent declined| R
    A -->|Consent granted| U["UNDER_TRIAGE"]
    U -->|Failed or invalid score| Q["TRIAGE_PENDING"]
    Q -->|Eligible staff retry| U
    U -->|EMERGENCY| R
    U -->|Other band| P
    P -->|Eligible slot found| O["AWAITING_PATIENT_RESPONSE"]
    P -->|Urgent and no same-day slot| R
```

- **T5.** `DemoEmergencyCriteria.match()` checks the reason and symptoms when `PORTAL_DEMO_EMERGENCY_OVERRIDE` is enabled. The rules recognize clearly scoped denials and can flag uncertain wording. On a match, `AppointmentRequestService` locks and reloads the appointment, then checks the current intake again. `Appointment.referForSafety()` records a `SafetyReferral` and retains applicable validation errors. Routing to clinical staff takes precedence over scoring, consent, and booking validation. The owner’s screen shows guidance and posts to `.../emergency-guidance/presented`, which records when the guidance was presented. Staff triage retry and automated proposals are blocked for these referrals. [Emergency criteria](src/main/java/com/patientportal/application/appointment/DemoEmergencyCriteria.java) · [Safety referral and receipt](src/main/java/com/patientportal/domain/appointment/model/Appointment.java)
- **Visit type and consent.** `LAB`, `IMMUNIZATION`, and `PROCEDURE` bypass scoring. `CONSULTATION` and `FOLLOW_UP` require affirmative ML consent to enter triage. Missing consent leaves an otherwise valid request in `VALIDATED`. Declined consent sends it to `REFERRED_TO_CLINICAL_STAFF`. Information confirmation is required separately during validation. [Submission routing](src/main/java/com/patientportal/application/appointment/AppointmentRequestService.java) · [Visit types](src/main/java/com/patientportal/domain/appointment/model/VisitType.java)
- **Scoring.** `AppointmentTriageService.startForSubmission()` calls `Appointment.startTriage()` and `TriageAssessment.start()`. Its `score()` passes clinical fields to the selected `TriageEngine`. `TriageEngineConfig` defaults to `MockTriageEngine`, which returns 50. The opt-in `FastApiTriageEngine` uses `RestClient` against loopback FastAPI under the explicit `dev` profile. Spring maps a valid score with `UrgencyScore.band()`. The assessment stores the result and audit events. Staff can see the score and band in triage details. [Triage service](src/main/java/com/patientportal/application/triage/AppointmentTriageService.java) · [Engine configuration](src/main/java/com/patientportal/infrastructure/triage/TriageEngineConfig.java) · [Score bands](src/main/java/com/patientportal/domain/triage/model/UrgencyScore.java)
- **Failure and retry.** Unavailable engine calls and invalid scores produce assessment status `PENDING_REVIEW`, with reason `ASSESSMENT_UNAVAILABLE` or `ASSESSMENT_INVALID`. The appointment becomes `TRIAGE_PENDING`. `StaffAppointmentController.retry()` delegates to `StaffAppointmentMonitoringService.retry()`, which verifies staff access, locks the patient, reloads the appointment, and checks the expected revision. `AppointmentTriageService.retry()` requires one pending assessment and appends to that assessment’s audit history. [Staff controller](src/main/java/com/patientportal/presentation/controller/StaffAppointmentController.java) · [Staff monitoring service](src/main/java/com/patientportal/application/appointment/StaffAppointmentMonitoringService.java)

## 4. Finding a slot and holding it

`AutomaticAppointmentProposalService.submitIfReady()` asks `AppointmentSchedulingService.findCandidates()` for the top candidate. The latter chooses a search policy based on visit type and the completed triage assessment, then calls `SlotGenerationService.generate()`, `generateEarliest()`, or `generateAvoidingPatientSlots()`. The search filters overlaps with the patient's confirmed appointments and applicable live holds before ranking candidates.

| Routing | How candidates are ranked or handled |
| --- | --- |
| Planned services and `ROUTINE` (0–30) | Rank by preferred facility, doctor, date, and time-window fit, in that order, then by chronological order with stable tie-breakers. |
| `SOON` (31–60) | Rank by earliest start first, then apply the preference ranking to ties. |
| `URGENT` (61–80) | Search only the same day. If no candidate is available, refer to clinical staff. |
| `EMERGENCY` (81–100) | Refer to clinical staff during triage. |

The generator evaluates start times in 15-minute steps. `ClinicSchedulingPolicy` defines clinic hours, working days, and the 90-day horizon. `VisitSchedulingPolicy.forVisitType()` supplies duration and resources. Consultations take 30 minutes and follow-ups 15 with a doctor, room, and facility. Lab and immunization take 15 minutes with a nurse, room, and facility. Procedures take 45 minutes with a doctor, nurse, room, and facility.

`ResourceAvailabilityService.isAvailable()` reads the staff, facility, room, working schedule, and reservation repositories. A resource must be active and its schedule must cover the full slot. Doctors, nurses, and rooms are exclusive across overlapping slots. Facilities are shared and still require schedule coverage. The generator chooses the first available clinician of each required type for a candidate time and an available room within each eligible facility. Availability and ranking make the preferred window a preference. For example, another doctor can support the same slot only if the room and other required resources are available too.

After picking a candidate, `ProposalHolds.tryHold()` acquires booking locks, checks the current safety state, and calls `canBook()` to recheck resources, confirmed patient overlaps, and other live offers for that patient. It saves a `ResourceReservation` in `HELD` and returns a proposal with its hold ID and deadline. The deadline is the earlier of slot start and the configured hold duration from now, which defaults to 30 minutes. `Appointment.proposeAppointment()` sets `AWAITING_PATIENT_RESPONSE`. If an ordinary triaged request or an eligible planned service finds no slot, it ends in `AWAITING_PROPOSAL`. A patient can also request an alternative for a historical planned service still in `VALIDATED`.

[Proposal orchestrator](src/main/java/com/patientportal/application/appointment/AutomaticAppointmentProposalService.java) · [Scheduling and urgency](src/main/java/com/patientportal/application/appointment/AppointmentSchedulingService.java) · [Slot generation and ranking](src/main/java/com/patientportal/application/appointment/SlotGenerationService.java) · [Visit rules](src/main/java/com/patientportal/domain/appointment/policy/VisitSchedulingPolicy.java) · [Availability](src/main/java/com/patientportal/domain/resource/service/ResourceAvailabilityService.java) · [Holds](src/main/java/com/patientportal/application/appointment/ProposalHolds.java)

## 5. Responding to the proposal and managing the booking

```mermaid
flowchart LR
    O["AWAITING_PATIENT_RESPONSE"] -->|Accept and reserve| A["PROPOSAL_ACCEPTED"]
    A -->|Same transaction| C["CONFIRMED"]
    O -->|Reject and release hold| R["PROPOSAL_REJECTED"]
    O -->|Hold expires| W["AWAITING_PROPOSAL"]
    R -->|Request another slot| W
    W -->|New offer and hold| O
    C -->|Cancel| X["CANCELLED"]
    C -->|Confirm replacement| S["RESCHEDULED"]
    C -->|Staff completes visit| D["COMPLETED"]
    C -->|Staff records absence| N["NO_SHOW"]
```

| Action | Actual method sequence and result |
| --- | --- |
| **Accept** | `POST .../proposal/accept` → `AppointmentBookingService.accept()` → load current record, lock patient and resources, reload, and check the same proposal, deadline, and availability. `confirmLocked()` calls `Appointment.acceptProposal()`, promotes the matching hold to `RESERVED`, and calls `Appointment.confirm()` with an `APT-…` number. Confirmation, reservation, and the alert commit together. A historical offer without a hold creates its reservation at this step. An availability conflict can commit the return to `AWAITING_PROPOSAL` before the controller responds with HTTP 409. |
| **Reject or ask again** | `POST .../proposal/reject` → `reject()` releases the live hold and changes the status to `PROPOSAL_REJECTED`. `POST .../proposal/alternative` → `alternative()` requests a fresh search. A rejected proposal’s exact slot is excluded from that search. A live offer must be resolved before requesting another one. |
| **Expire** | `ProposalHoldExpiryJob.expireHolds()` runs with a one-minute fixed delay and finds up to 100 expired holds per run. `ProposalHolds.expireCandidate()` locks and reloads the record, then `expireIfDue()` marks the matching hold `EXPIRED` and withdraws the offer. A hold stops blocking availability at its deadline. React uses `useProposalExpiry` to reflect the deadline, and proposal actions can process expiry before the background job runs. |
| **Cancel** | `POST .../cancel` → `AppointmentLifecycleService.cancel()`. The service checks ownership, revision, confirmed status, and matching reservation under lock. Cancellation requires a reason and at least 24 hours before slot start. `Appointment.cancel()` updates the state, and the service releases the reservation and records the alert. |
| **Reschedule** | `POST .../reschedule` → `AppointmentLifecycleService.reschedule()`. The patient selects a separate offer they own. It must have the same visit type, a non-overlapping slot, and a current revision. The service locks the combined allocations, confirms the replacement, calls `markRescheduled()` on the original, releases the original reservation, and records the rescheduling alert. An expired replacement leaves the original booking intact. |
| **Record attendance** | `POST /api/staff/appointments/{id}/complete` or `/no-show` → `AppointmentLifecycleService.complete()` or `markNoShow()` → `recordAttendance()`. Authorized staff can complete from slot start or record a no-show from slot end. The service locks and checks the confirmed appointment and reservation before updating the status. Attendance requires staff action. |

The patient’s `/upcoming` list shows future confirmed bookings. `/history` contains previously confirmed bookings outside that set, including past visits and cancellations. The staff dashboard uses `StaffAppointmentMonitoringService.counts()`, `search()`, and `detail()` for submitted appointments, and `triageDetail()` for assessments. Staff search resolves current patient names for the returned page. Drafts remain private to their owners. `NotificationAlerts` writes booking alerts, and `AppointmentReminderJob.generateDueReminders()` delegates to `AppointmentReminderService` for scheduled reminders.

[Booking service](src/main/java/com/patientportal/application/appointment/AppointmentBookingService.java) · [Lifecycle service](src/main/java/com/patientportal/application/appointment/AppointmentLifecycleService.java) · [Hold expiry job](src/main/java/com/patientportal/infrastructure/scheduling/ProposalHoldExpiryJob.java) · [Staff monitoring](src/main/java/com/patientportal/application/appointment/StaffAppointmentMonitoringService.java) · [Reminder job](src/main/java/com/patientportal/infrastructure/scheduling/AppointmentReminderJob.java)

## 6. Persistence, transactions, and lock order

| Record | Repository and mapping chain | PostgreSQL storage |
| --- | --- | --- |
| Appointment | `AppointmentRepository` → `PostgresAppointmentRepository` → `AppointmentMapper` and `AppointmentJpaEntity` → `AppointmentJpaRepository` | `appointments` plus collection tables such as `appointment_validation_errors`, `appointment_medications`, and `appointment_required_resources`. The proposal and safety referral are stored with the appointment. [Appointment persistence](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment) |
| Assessment | `TriageAssessmentRepository` → `PostgresTriageAssessmentRepository` → `TriageAssessmentMapper` and `TriageAssessmentJpaEntity` → `TriageAssessmentJpaRepository` | `triage_assessments` and `triage_assessment_audit_entries`. [Assessment persistence](src/main/java/com/patientportal/infrastructure/persistence/postgres/triage) |
| Reservation | `ResourceReservationRepository` → `PostgresResourceReservationRepository` → `ResourceReservationMapper` and `ResourceReservationJpaEntity` → `ResourceReservationJpaRepository` | `resource_reservations` and `resource_reservation_allocations`. Statuses are `HELD`, `RESERVED`, `RELEASED`, and `EXPIRED`. [Reservation persistence](src/main/java/com/patientportal/infrastructure/persistence/postgres/reservation) |

The application service owns the transaction. `startForSubmission()` and `submitIfReady()` use `Propagation.MANDATORY` to join their caller’s transaction. That lets submission save the assessment, proposal, and hold as one unit when applicable. Confirmation and rescheduling group their reservation and appointment changes with their alerts.

Concurrency checks protect different parts of the operation:

1. **Screen revision.** Actions such as proposal acceptance and cancellation send `expectedUpdatedAt`. A stale value produces HTTP 409. Rescheduling checks both appointments.
2. **Booking lock.** `PostgresBookingLocks.acquire()` takes transaction-scoped advisory locks on the patient first, then sorted, deduplicated keys for exclusive resources. The workflow reloads the appointment after acquiring the required locks and rechecks the reservation or availability before writing.
3. **Row version.** JPA `@Version` guards appointment, assessment, and reservation writes against concurrent updates to those records.
4. **Candidate retry.** `CandidateRetries.run()` permits up to three transaction attempts when candidate contention makes a hold fail. `CandidateRetries.score()` reuses the score or engine failure for identical clinical input during those attempts. This retry is for slot contention. The FastAPI adapter adds no HTTP retries.

Remote scoring runs inside the submission transaction before proposal holds are acquired. A staff retry waits for the engine while holding the patient lock. The FastAPI connect and read timeouts default to 500 ms and 2 s, respectively.

[PostgreSQL locks](src/main/java/com/patientportal/infrastructure/persistence/postgres/reservation/adapter/PostgresBookingLocks.java) · [Candidate retries](src/main/java/com/patientportal/application/appointment/CandidateRetries.java) · [HTTP conflict handling](src/main/java/com/patientportal/presentation/exception/AppointmentExceptionHandler.java)

## 7. Worked example

A synthetic patient requests a consultation, enters a reason of `cough`, provides age 35, selects no current medication, confirms the details, and grants ML consent. Assume the request passes validation, the default mock is selected, and the earliest eligible slot is Monday from 09:00 to 09:30.

1. The patient saves and submits. The appointment moves from `DRAFT` through `SUBMITTED` and `VALIDATED`, keeping its `REQ-…` reference.
2. The mock returns **50**, so the assessment completes as `SOON`. The scheduler chooses the earliest eligible 30-minute slot with a doctor, room, and facility. The patient sees the proposal and hold deadline.
3. The patient accepts before expiry. The backend promotes the same hold to `RESERVED`, assigns an `APT-…` number, and saves a confirmation notification. The booking appears in Upcoming.
4. On the visit day, a staff member records completion at or after the slot starts. The appointment becomes `COMPLETED` and appears in History.

## 8. Current implementation and planned work

The workflow above is implemented, including temporary reservations, background expiry, patient booking actions, and staff attendance. The FastAPI model and the T5 criteria are **demo implementations**. The T5 flag defaults to off. The saved model identified zero of 199 validation emergencies. Its use is restricted to local synthetic data.

The specification still leaves detailed planned-service eligibility, an approved clinical handoff and resolution workflow, and production privacy and clinical validation open. The current referral state makes requests visible to staff, and the consent paths described above are the current routing. The demo assessment records outcome and reason timestamps. Persisted per-attempt model-version auditing remains future work.

[Appointment and triage specification](SPECIFICATION.md) · [Verified implementation progress](PROGRESS.md) · [FastAPI demo and configuration](ai-triage/api/README.md)
