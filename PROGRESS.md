


# Patient Portal Progress

## Temporary proposal holds

- PostgreSQL stores a temporary `ResourceReservation` with each new proposal. The hold lasts up to 30 minutes by default and ends no later than slot start. Live holds block overlapping exclusive resources and offers for the same patient. Facilities remain shared. At the deadline, availability opens immediately and scheduled cleanup clears the expired proposal.
- Acceptance promotes the original hold ID. Rejection releases a live hold. Expired accept, reject, and reschedule actions commit the expiry and request reset before returning HTTP 409. A failed reschedule preserves the original booking.
- Candidate retries run in separate service transactions with patient-first advisory locking and reuse the triage engine outcome for the request. Each failed attempt rolls back before the next search starts. Legacy reservations and offers use the existing booking path with the new availability checks.
- The patient portal displays the deadline, stops offering acceptance at expiry, and lets the patient request a fresh proposal. It displays the deadline in the rescheduling comparison as well. [CURRENT_TASK.md](CURRENT_TASK.md) · [SPECIFICATION.md](SPECIFICATION.md#9-scheduling-proposals-and-reservations-sch)
- All 452 Maven tests passed against disposable PostgreSQL 18.6, with zero failures, errors, or skips. The tests cover competing proposals, exact expiry and cleanup, acceptance races, rollback, and preservation of the original booking after replacement expiry. Frontend lint and build passed. Headless Edge verified the deadline with a 20-second configured hold, fresh proposal and acceptance, and expired replacement behavior including HTTP 409 and the saved original booking.
- A separate PostgreSQL restart check verified legacy proposal acceptance and persistence of an active hold across application restarts.
- Follow-up tests raced a held reschedule against cancellation and expiry cleanup, and raced two requests from the same patient with separate room and nurse allocations. Both cases preserved consistent bookings and holds. Slot generation excluded overlapping offers and allowed adjacent slots.
- Verified the in-place upgrade from `fe1abe6` on disposable PostgreSQL 18.6 using the existing Hibernate schema-update configuration. The new version added four nullable hold columns and preserved legacy appointment, reservation, and allocation data exactly. The upgraded application accepted a pre-upgrade offer and created and confirmed a new held offer.
- All 456 Maven tests passed in the follow-up run, with zero failures, errors, or skips. Frontend lint and build passed. [CURRENT_TASK.md](CURRENT_TASK.md)

## Administrator dashboard and reminder settings verified on 2026-12-11

- Added an admin-only Bootstrap dashboard at `/admin` with the saved reminder lead time or an unset state and a link to the existing staff appointment dashboard. Saving uses the existing API and accepts whole numbers from 1 through 90 calendar days.
- The form keeps the saved configuration visible during edits and blocks repeat submissions while saving. After an uncertain save, it reads the current setting before allowing another write. [CURRENT_TASK.md](CURRENT_TASK.md)
- Frontend lint and build passed, along with all 32 targeted Maven reminder, records, and JWT tests. Headless Edge checks through Vite and Spring Boot with disposable PostgreSQL verified unset and saved configurations, both boundaries, invalid input, a lost response and retry, admin-only access, staff monitoring navigation, and keyboard and responsive layouts.

## Staff dashboard and workflows verified on 2026-12-11

- Added interactive status cards, a recent appointment list, exact identifier search, and paginated status and visit-type filters. Staff appointment responses reuse the existing lookup for assigned facility, clinician, and room names. Office staff and administrators can open appointment details through the shared portal layout.
- Added triage assessments and ordered audit history, pending triage retry, and confirmed booking attendance actions. Appointment writes send the exact displayed revision and refresh saved data after a conflict. The office staff insurance queue supports one verification or rejection with a patient-facing reason. A competing decision reloads the saved result and removes the item from the pending list on return.
- Frontend lint and build passed. All 131 targeted Maven appointment, records, and JWT tests passed, including resource names in staff list and detail responses. Headless Edge checks through Vite, Spring Boot, and disposable PostgreSQL 18.6 verified role restrictions, dashboard filtering and pagination, protected links, resource names, attendance timing, stale and successful triage retry, a simulated still-pending retry, insurance concurrency, keyboard focus, and responsive layouts. [CURRENT_TASK.md](CURRENT_TASK.md)

## Patient draft deletion verified on 2026-12-11

- Patients can delete never-submitted drafts from the request list or detail page after confirming. The list refreshes after deletion, and the dashboard fetches fresh pending counts on return. Submitted requests retain their history even when reopened as drafts.
- The owner-only API checks the exact saved revision and removes the draft and owned collection rows in one PostgreSQL transaction. Tests verified rollback and races against another delete, a draft edit, and submission.
- Frontend lint and build passed. Headless Edge verified confirmation and cancellation, a pending delete, stale-revision recovery, dashboard count refresh, and protection of reopened drafts. [CURRENT_TASK.md](CURRENT_TASK.md)
- All 64 focused tests and all 444 Maven tests passed using disposable PostgreSQL 18.6, with zero failures, errors, or skips.

## Optional doctor and facility selection verified on 2026-12-11

- Patients can choose an active doctor or facility, or leave either preference open. The existing IDs and scheduling priorities apply. Nurses and rooms are assigned automatically. The picker preserves saved values when a catalog cannot load and leaves the existing time controls and saved time precision intact.
- Proposals and booking details display names from the actual assignments. Older bookings can still show the names of inactive resources. PostgreSQL stores optional staff specialization, and dev seeding fills only missing specializations for matching demo doctors.
- Frontend lint and build passed, and all 436 Maven tests passed with zero failures, errors, or skips using disposable PostgreSQL 18.6. A focused API rerun covered inactive historical assignments. Headless Edge checks verified catalog failure and retry, independent preference changes, exact time preservation, and rendered names in a proposal and its confirmed booking. [CURRENT_TASK.md](CURRENT_TASK.md)

## Appointment time preferences verified on 2026-12-11

- Added a responsive time-window selector to the appointment draft form. Any time maps to 09:00–17:00, Morning to 09:00–12:00, and Afternoon to 12:00–17:00 in clinic-local time. Custom time shows the existing start and end inputs.
- Presets use the existing `preferredStartTime` and `preferredEndTime` fields. Saved ranges reopen in the matching preset or as Custom time. Incomplete drafts, untouched time precision, and existing date, doctor, and facility preferences are preserved.
- Frontend lint and build passed. All 141 targeted appointment API and scheduling tests passed against disposable PostgreSQL 18.6 where applicable. Headless Edge checks verified each preset’s saved values, draft reloads, partial and precise custom ranges, responsive and keyboard behavior, and proposal generation after submitting Morning.

## Patient dashboard verified on 2026-12-10

- Patient home now shows a personalized welcome and a prominent Request Appointment button that opens the existing request workflow. Clickable Bootstrap cards summarize upcoming bookings, requests needing action, the latest insurance submission, and total notifications. The dashboard also shows the next appointment, three prioritized actions, up to three recent notifications, and quick links.
- Five authenticated reads load in parallel through the existing Axios client. Each section handles its own loading, empty, and error states. Retries fetch only the affected data, and leaving the dashboard cancels active reads. [CURRENT_TASK.md](CURRENT_TASK.md)
- Frontend lint and build passed. All 121 targeted Maven appointment, records, and JWT tests passed. Headless Edge checks used Vite, Spring Boot, and disposable PostgreSQL 18.6 with synthetic accounts. They verified API-derived counts, sorting and links, mobile and desktop layouts, keyboard focus, independent loading and retry, and isolation through sign-out, expiry, and role changes. The empty insurance response and browser expiry were simulated.

## Patient profile, records, and notifications frontend verified on 2026-12-10

- Added patient-only Profile, Records, and Notifications pages within the shared Bootstrap layout. The profile shows identity fields as read-only and saves the patient phone, complete address, and complete emergency contact in one request.
- Patients can submit insurance and track pending, verified, or rejected submissions. Corrections create a new submission. Member and group numbers appear on detail only. Read-only bills preserve exact decimal amounts and currency codes. Lab report details render results as plain text with line breaks.
- The notification feed follows the server’s order and page counts. It refreshes from page one and links to the relevant owned appointment or insurance submission, including both bookings for a rescheduled appointment. [CURRENT_TASK.md](CURRENT_TASK.md)
- Frontend lint and build passed. All 31 targeted Maven records, notification, and JWT tests passed against disposable PostgreSQL 18.6 where applicable. Headless Edge checks through Vite and Spring Boot verified contact validation and persistence, insurance review outcomes, precise amounts and literal lab text, feed pagination and links, ownership and staff denial, retry and session expiry handling, and keyboard and responsive layouts.

## Patient booking frontend verified on 2026-12-10

- Added patient-only Upcoming and History views under My appointments. They preserve the server’s order and link to the shared appointment detail page for clinic-local slots, booking references, cancellation reasons, and lifecycle dates.
- Patients can confirm cancellation with a reason or review an existing same-type proposal and confirm a reschedule. The UI sends the exact displayed revisions and uses the saved results. The original and replacement link to each other immediately after rescheduling. The original retains its replacement link on later reads.
- Booking conflicts and uncertain responses reload the saved records before another attempt. Rescheduling refreshes both records and requires the patient to review and confirm again. The Spring Boot APIs continue to enforce ownership, the cutoff, availability, and atomic reservation changes. [CURRENT_TASK.md](CURRENT_TASK.md)
- Frontend lint and build passed. All 94 patient appointment API tests and 14 JWT acceptance tests passed against disposable PostgreSQL 18.6 where applicable. Headless Edge checks through Vite and Spring Boot verified cancellation and cutoff, both exact reschedule revisions, the resulting lists and links, an overlapping proposal, stale original and replacement revisions, recovery after a lost cancellation response, role and ownership checks, and mobile, desktop, and keyboard navigation.

## Patient appointment request frontend verified on 2026-12-10

- Added patient-only request list and detail views inside the shared Bootstrap portal layout. Patients can create and save incomplete drafts, open saved requests through direct links, submit current edits, and reopen invalid requests under the original reference.
- The draft form supports all five visit types, optional clinical data for planned services, and separate information confirmation and automated triage consent. Full draft replacements preserve unanswered and explicitly empty lists, optional resource and preference fields, and clinic-local date and time values.
- Request details display saved validation errors and workflow status, active proposals, and booking information. Proposal actions send the current detail revision and reload the saved request after HTTP 409. The frontend uses the existing patient APIs and authentication. [CURRENT_TASK.md](CURRENT_TASK.md)
- Frontend lint and build passed. All 94 patient appointment API tests and 14 JWT acceptance tests passed against disposable PostgreSQL 18.6 where applicable. Headless Edge smoke tests through Vite and Spring Boot covered incomplete drafts, all visit types and consent answers, HTTP 200 validation and correction, rejected saves and duplicate-action protection, a real stale revision followed by an alternative and booking, patient ownership, staff denial, and keyboard and responsive layouts.

## Separate patient and staff sign-in verified on 2026-12-10

- Added `/login/patient` for patients and `/login/staff` for office staff and administrators. Both pages use the shared Bootstrap form and layout. The root and legacy `/login` lead to patient sign-in for signed-out users. Protected links choose the appropriate login and restore the destination when the account has access.
- The shared Axios client and authentication Context check the roles from `/api/auth/me` before activating the bearer token. A mismatch leaves the user signed out and points to the other login. Leaving the form cancels pending sign-in. Sign-out, expiry, and authenticated 401 return users to the login page they used.
- Frontend lint and build passed, and all 14 Maven JWT acceptance tests passed. Headless Edge checks used the Vite proxy, Spring Boot, and disposable PostgreSQL 18.6 with synthetic accounts. They verified all allowed and rejected role combinations, cancellation after delaying the `/me` response, absence of bearer authentication and browser storage after rejection, deep links, reloads, sign-out, invalid credentials, a real API 403, and simulated expiry and authenticated 401. [CURRENT_TASK.md](CURRENT_TASK.md)

## Frontend authentication, routing, and layouts verified on 2026-12-10

- Reused the Vite React scaffold and connected sign-in to `POST /api/auth/login` and `GET /api/auth/me` through an Axios client. The token stays in memory and is cleared on sign-out, at JWT expiry, or on a 401 for the active token. Reloading requires sign-in. A 403 displays access denied and keeps the session.
- Added shared responsive Bootstrap layouts and protected landing pages for patients, office staff, and administrators. An administrator can open the staff section. On sign-in, an allowed deep link takes precedence over the default role landing page.
- `npm run lint`, `npm run build` (including TypeScript), and all 14 Maven JWT acceptance tests passed. Headless Edge smoke checks used Spring Boot and disposable PostgreSQL 18.6 with synthetic accounts for all three roles. They covered role navigation, direct links, sign-out, reload, invalid input and credentials, pending sign-in, a real API 403, empty browser storage, keyboard navigation, and mobile and desktop layouts. The browser test simulated a network failure, an authenticated 401, and the clock advancing past JWT expiry.
- Local development uses Vite’s `/api` proxy to Spring Boot on port 8080. Deployment assumes a shared origin with an SPA fallback. Feature screens and trained ML integration remain deferred. [CURRENT_TASK.md](CURRENT_TASK.md)

## In-portal reminders and alerts verified on 2026-12-10

- Administrators can save a shared lead time of 1–90 calendar days. The hourly job uses the existing clinic clock and runs reminders only on the exact due date for confirmed appointments, lab tests, and immunizations. Reminders start after an administrator configures the setting.
- The scheduler rechecks each appointment under its existing patient booking lock. PostgreSQL prevents duplicate notifications across concurrent runs. Cancelled or replaced bookings are ineligible for new reminders. A confirmed replacement uses its own booked date.
- Ordinary confirmation, cancellation, rescheduling, and final insurance decisions write portal alerts in the same transaction as the source change. An authorized patient feed returns only the patient's own notifications, with predefined text and minimal booking or decision information. [CURRENT_TASK.md](CURRENT_TASK.md)
- All 124 focused tests and all 433 Maven tests passed with zero failures, errors, or skips against disposable PostgreSQL 18.6. The full run covered the clinic-local date boundary, duplicate protection, cancellation races, replacement reminders, and rollback when either a source write or alert write fails.

## Insurance, bills, and lab reports verified on 2026-12-10

- Patients can submit insurance details, track review status, and see a rejection reason when applicable. Active office staff can find pending submissions, verify coverage manually, and record one decision. PostgreSQL stores the decision, reviewer, and timestamp together. Competing decisions produce one committed result.
- Patients can list and view their own bills and lab reports through read-only APIs. Lab result text appears in detail responses. Insurance member and group numbers appear only in authorized detail responses.
- Dev startup seeds synthetic insurance, bills, and reports for the existing demo patients using deterministic IDs. Rerunning the initializer preserves the original rows and any decisions made through the portal. Record ingestion and profile changes remain pending. [CURRENT_TASK.md](CURRENT_TASK.md)
- All 31 focused tests and all 423 Maven tests passed with zero failures, errors, or skips against disposable PostgreSQL 18.6. The tests verify ownership, office staff authorization, patient foreign keys, exact bill amounts, rollback and concurrent review, and repeatable dev seeding.

## Staff appointment dashboard and patient request list verified on 2026-12-10

- Active office staff and administrators can view submitted appointment counts, search by exact appointment ID, request reference, or booking number, and combine status and visit-type filters. PostgreSQL orders and paginates results using the full stored update timestamp. Staff detail and attendance routes treat current drafts, including reopened drafts, as unavailable.
- Staff triage views show the saved assessment, optional score and derived band, and ordered audit events. Retry reuses the existing triage and proposal services and checks the appointment revision after acquiring the patient booking lock. Concurrent requests for the same revision produce one engine attempt. Clinical handoff coordination remains pending.
- Patients can list their own incomplete drafts and submitted requests. Their summaries include applicable proposals and bookings and omit triage scores, bands, and assessment audit data. [CURRENT_TASK.md](CURRENT_TASK.md)
- All 81 focused tests and all 410 Maven tests passed with zero failures, errors, or skips using disposable PostgreSQL 18.6. REST and PostgreSQL tests exercised draft and triage privacy, current account and role checks, timestamp precision, concurrent retry, and rollback after engine and database failures.

## Appointment lifecycle verified on 2026-12-10

- Patients can cancel a confirmed booking through the exact 24-hour cutoff. The appointment status and matching reservation release commit together. Upcoming appointments and history are owner-only, retain booked details and lifecycle metadata, and omit triage scores, bands, and audit history.
- Rescheduling uses an existing proposal for the same visit type and a non-overlapping future slot. The existing PostgreSQL locks cover the patient and both allocations. A successful swap confirms and reserves the replacement, links it from the original, and releases the original reservation in one transaction. A scheduling conflict preserves the original booking and replacement proposal.
- Office staff and administrators can record completion from slot start or a no-show from slot end. These actions retain the original reservation. Elapsed time alone leaves the booking status unchanged.
- PostgreSQL acceptance tests cover ownership, stale revisions, mismatched reservations, the cutoff and attendance boundaries, and conflicts with ordinary acceptance and competing bookings. Forced write failures verify rollback for cancellation, original-booking updates, and replacement confirmation. [CURRENT_TASK.md](CURRENT_TASK.md)
- The initial focused booking, security, and persistence suite passed all 134 tests. The final targeted rerun passed all 10 tests, and the final `mvn test` run passed all 389 tests with zero failures, errors, or skips using disposable PostgreSQL 18.6.

## Patient appointment booking verified on 2026-12-10

- Patients can accept or reject their own proposal, request an alternative, and read the confirmed booking. Replacements exclude the rejected interval before ranking and preserve urgency routing and planned-service bypass. Patient responses continue to omit triage scores, bands, and audit history.
- Confirmation and its matching reservation commit in one transaction. PostgreSQL locks serialize competing bookings for the same patient or exclusive resource. Acceptance rechecks the clock, resource availability, and patient overlap after acquiring the locks. An availability conflict commits the reset to `AWAITING_PROPOSAL` before HTTP 409.
- PostgreSQL tests verified races for a shared patient, doctor, nurse, or room, successful adjacent and shared-facility bookings, and rollback after a failed confirmation write. All 102 focused tests and all 362 Maven tests passed with zero failures, errors, or skips, using disposable PostgreSQL 18.6 where applicable. [CURRENT_TASK.md](CURRENT_TASK.md)

## Automatic patient appointment processing verified on 2026-12-10

- Patient submission now starts the existing mock triage automatically after successful validation for consenting consultations and follow-ups. Validation, assessment, and proposal or referral share the submission transaction. Planned services retain their direct proposal path and bypass triage.
- Patient API tests verified consent and authorization gates, engine failure and malformed scores, empty searches, urgency referral, and owner-only proposal access. Responses omit triage scores, bands, and audit history.
- PostgreSQL verified a single committed assessment and proposal after competing submissions and rollback of all three changes after a failed write. All 109 focused tests and all 346 Maven tests passed with zero failures, errors, or skips, using disposable PostgreSQL 18.6 where applicable. [CURRENT_TASK.md](CURRENT_TASK.md)

## Automatic proposal submission verified on 2026-12-10

- Successful planned-service validation and eligible triage completion or retry now submit the highest-ranked suitable proposal directly to the patient. The existing appointment transaction saves the proposal and advances to `AWAITING_PATIENT_RESPONSE`. Empty searches preserve the current workflow, including urgent same-day referral.
- Proposal submission enforces system-selected resources and the configured visit duration while preserving patient intake. The existing owned appointment response shows the active proposal and includes `doctorId` and `nurseId` when assigned. Patient-facing responses omit triage scores, urgency bands, and assessment audit data.
- PostgreSQL tests verified proposal persistence, competing writes, and rollback of the appointment and assessment. All 138 focused tests and all 337 Maven tests passed with zero failures, errors, or skips, including integration tests against disposable PostgreSQL 18.6. [PostgreSQL triage and proposal tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/triage/PostgresAppointmentTriageServiceTest.java)

## Urgency-based scheduling verified on 2026-12-09

- Scheduling reads the existing completed triage assessment for an eligible consultation or follow-up. ROUTINE keeps standard preference ranking. SOON ranks earliest suitable starts before preference ties and the result limit. URGENT searches only the remaining clinic-local day. EMERGENCY remains referred and skips scheduling. Validated lab, immunization, and procedure requests bypass triage and use standard scheduling.
- A successful empty same-day search moves an urgent appointment to `REFERRED_TO_CLINICAL_STAFF` through a guarded appointment transition. Tests verified referral after clinic closure, elapsed slots, and room conflicts even when tomorrow had openings. The completed assessment and audit remain intact. A failed write rolls back the referral.
- All 84 focused tests passed, including 5 new PostgreSQL urgency cases. The full `mvn test` run passed all 318 tests with zero failures, errors, or skips, including tests against disposable PostgreSQL 18.6. [PostgreSQL urgency tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/reservation/PostgresUrgencySchedulingTest.java)

## Automatic slot generation verified on 2026-12-09

- Added a read-only service that returns existing `AppointmentProposal` values for strictly future slots. It uses visit-type duration and resource requirements, the clinic's booking horizon, and a 15-minute grid anchored at clinic opening.
- The service discovers active facilities, their own active rooms, and the required active clinicians. It uses the existing availability checks for the entire slot and emits at most one candidate per facility and start time. Clinicians come from the shared pool because the catalog has no facility assignments for staff.
- Candidates are ranked by preferred facility, doctor, date, and full time-window match, followed by chronological and stable resource-ID order. The result limit is applied after ranking. Valid alternatives are returned when preferences cannot be met.
- All 27 focused tests passed, including 16 new service cases and 2 new PostgreSQL cases. The full `mvn test` run passed all 282 tests with zero failures, errors, or skips, including integration tests against disposable PostgreSQL 18.6. The generation test verified unchanged appointment and reservation state. [Slot generation tests](src/test/java/com/patientportal/application/appointment/SlotGenerationServiceTest.java)

## Resource availability checks verified on 2026-12-09

- Added a framework-independent check for one resource and one slot. It verifies activity and type, clinic hours, and full weekly schedule coverage. Adjacent periods can cover a slot, and a gap makes it unavailable. Rooms also require an active parent facility.
- Doctors, nurses, and rooms are exclusive. The PostgreSQL query returns active reservations for the exact resource type and ID, and the domain uses `TimeSlot.overlaps` for exact boundaries. Shared facilities require schedule coverage and skip reservation conflict lookup. PostgreSQL verified that a reservation for one room leaves a second room and the shared facility available for the same slot.
- All 34 focused tests passed, including 25 new domain cases and 2 new PostgreSQL cases. The full `mvn test` run passed all 264 tests with zero failures, errors, or skips against disposable PostgreSQL 18.6 where applicable. Capacity management and booking coordination remain deferred. [Resource availability tests](src/test/java/com/patientportal/domain/resource/service/ResourceAvailabilityServiceTest.java)

## Visit-type scheduling policy verified on 2026-12-09

- Added a framework-independent `VisitSchedulingPolicy` that returns the existing `ResourceRequirements` and a Java `Duration` for each of the five visit types. The policy uses the visit type alone and rejects missing input.
- The approved development defaults are 30 minutes for a consultation, 15 minutes for follow-up, lab, or immunization, and 45 minutes for a procedure. Every visit requires a room and facility. Consultation and follow-up require a doctor, lab and immunization require a nurse, and procedures require both.
- All 6 focused domain tests passed. The full `mvn test` run passed all 237 tests with zero failures, errors, or skips, including the existing integration suites against disposable PostgreSQL 18.6. Applying the policy to appointments and allocating slots remain deferred. [Visit scheduling policy tests](src/test/java/com/patientportal/domain/appointment/policy/VisitSchedulingPolicyTest.java)

## Demo resource initialization verified on 2026-12-09

- The startup runner seeds resources only when `dev` is explicitly active. The initializer uses the existing repositories to add two synthetic doctors, two nurses, two facilities, three rooms, and nine weekly schedules. It creates no clinician accounts.
- The initializer fills missing compatible fixtures and preserves existing data, including customized staff details, inactive resources, and configured empty schedules. It skips conflicting IDs or email addresses and their dependent fixtures.
- Resource seeding runs in one serializable transaction. PostgreSQL tests verified that a repeat run creates no duplicates and a late write failure rolls back the entire resource seed while preserving pre-existing data.
- All 9 focused tests passed, including 5 new PostgreSQL integration cases. The full `mvn test` run passed all 231 tests with zero failures, errors, or skips against disposable PostgreSQL 18.6 where applicable. [PostgreSQL demo initialization tests](src/test/java/com/patientportal/infrastructure/initialization/PostgresDemoResourceInitializerTest.java)

## Resource catalog and working schedule PostgreSQL persistence verified on 2026-12-09

- Added JPA entities, mappers, Spring Data repositories, and PostgreSQL adapters behind the existing facility, room, and schedule interfaces. PostgreSQL enforces the room-to-facility foreign key and one schedule per composite resource type and ID. Catalog updates preserve names and facility membership and reject stale reactivation.
- Working schedules preserve ordered weekly periods at nanosecond precision and distinguish a configured empty schedule from an absent one. Schedule saves validate clinician IDs and types through the existing Staff repository. Staff records and mappings are unchanged.
- PostgreSQL tests verified direct foreign-key and unique-key violations, rollback after a failed period write, and optimistic locking when overlapping transactions replace the same schedule. Only the winning periods persisted.
- All 42 focused cases passed, including 15 new PostgreSQL integration cases. The full `mvn test` run passed all 226 tests against disposable PostgreSQL 18.6 with zero failures, errors, or skips. Availability calculation, slot allocation, booking coordination, APIs, and production migrations remain deferred. [PostgreSQL resource tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/resource/PostgresResourceRepositoryTest.java)

## Resource catalog and working schedules verified on 2026-12-09

- Added immutable `Facility` and `Room` models. Rooms retain their facility ID, and deactivation preserves identity and membership. Doctor and nurse schedules reuse the existing `Staff` ID and derive their resource type from `StaffType`.
- Added immutable weekly working schedules keyed by resource type and ID. The domain accepts empty schedules, split shifts, and adjacent periods, and rejects invalid times and overlaps on the same weekday. Replacing periods preserves the resource reference and the original schedule.
- Added domain repository interfaces for facilities, rooms, and working schedules.
- All 27 focused domain cases passed. The full `mvn test` run passed all 211 tests with zero failures, errors, or skips, including the existing integration suites against disposable PostgreSQL 18.6. [Working schedule domain tests](src/test/java/com/patientportal/domain/resource/model/WorkingScheduleTest.java)

## Resource reservation PostgreSQL persistence verified on 2026-12-09

- Added a separate JPA entity, mapper, Spring Data repository, and PostgreSQL adapter behind the existing domain repository interface. PostgreSQL stores one allocation row per reservation and resource type. The framework-independent restoration factory validates stored state and restores immutable resource assignments.
- Reserved and released reservations round trip with exact slot, reservation, and release timestamps. The adapter preserves booking details, permits identical saves, and rejects attempts to remove or replace a stored release. Optimistic locking protects overlapping releases of the same reservation.
- The 30 focused tests passed, including 7 new PostgreSQL integration cases. The full `mvn test` run against disposable PostgreSQL 18.6 passed all 184 cases with zero failures, errors, or skips. Scheduling, availability, double-booking prevention, booking coordination, and APIs remain pending. [PostgreSQL reservation tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/reservation/PostgresResourceReservationRepositoryTest.java)

## Resource reservation domain verified on 2026-12-09

- Added the immutable `ResourceReservation` aggregate and a domain repository contract with `save` and `findById`. A reservation links to its appointment by ID and reuses `TimeSlot` and `ResourceType` to record one concrete ID per allocated type.
- Reservations require a future slot and at least one valid allocation. Release creates a new terminal state and retains the original booking details. The tests cover defensive copying, reservation and release time boundaries, and repeated release rejection.
- All 23 focused domain cases passed. The full `mvn test` run passed all 177 cases with zero failures, errors, or skips, including the existing integration tests against disposable PostgreSQL 18.6. [ResourceReservationTest.java](src/test/java/com/patientportal/domain/reservation/model/ResourceReservationTest.java)

## Mock triage orchestration verified on 2026-12-09

- Added internal start and retry operations backed by a deterministic engine that returns 50 from a visit-type-only input. Existing Appointment guards require a validated, consenting consultation or follow-up at entry.
- ROUTINE, SOON, and URGENT advance to `AWAITING_PROPOSAL`. EMERGENCY refers the appointment to clinical staff and retains its score in the completed assessment. Scheduling owns the same-day slot check for URGENT scores of 61–80 and the clinical referral fallback.
- Expected engine unavailability and invalid or missing scores move both aggregates to pending review with distinct audit reasons. Explicit retry keeps the assessment ID and appends audit entries. Unexpected errors propagate and writes to both aggregates share a transaction.
- A repeated start preserves the first assessment. PostgreSQL tests verified that overlapping starts can both score but commit only one assessment, and that a database write failure rolls back both aggregates.
- `mvn test` passed all 154 cases with zero failures, errors, or skips. The run included 27 new application cases, 5 new orchestration cases against disposable PostgreSQL 18.6, and the existing PostgreSQL and JWT suites. That increment verified triage through the internal entry point. [PostgreSQL triage tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/triage/PostgresAppointmentTriageServiceTest.java)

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
| Patient appointment request API (APT-01–06, §13) | A patient can create, list, read, edit, submit, and reopen their own requests over HTTP. The owner-only list includes incomplete drafts. |
| Staff appointment monitoring (SCH-03, TRI-03–04, §13) | Office staff and administrators can see counts, search and filter submitted appointments, review assessment details, and retry eligible pending triage. |
| Insurance verification and record viewing (REC-01–03) | Patient-owned insurance submissions, manual office staff verification, and read-only bill and lab report access use PostgreSQL. Synthetic dev fixtures supply example records. |
| In-portal reminders and alerts (NOT-01–03) | Administrator lead-time settings, scheduled reminders, appointment and insurance alerts, and the patient notification feed use PostgreSQL. |

### Partial

| Requirement | Implemented and remaining |
| --- | --- |
| Patient profile (PAT-01–03) | GET and PUT select the patient from the authenticated principal. The JWT suite verifies HTTP profile ownership using mocked repositories. PUT validates contact fields and preserves name and email. When address or emergency contact is omitted, the nested DTO has no required-object constraint and the controller can throw a server error. Staff-verified changes and profile persistence across restart remain unverified. |
| Scheduling and attendance (SCH-01–06, LIFE-01–03, V5–V8) | Availability, slot generation, proposal responses, atomic booking and modification, upcoming appointments, history, staff attendance, and concurrent overlap protection are implemented. The provisional 24-hour cutoff includes the exact deadline. Specialty checks remain pending. |

### Pending

- **Trained ML and clinical handoff (TRI-01–06).** The internal mock workflow and assessment persistence are verified. Approved clinical inputs and privacy checks for real inference, trained model integration, and the clinical escalation and handoff workflow remain pending.
- **Records (REC).** Production ingestion of bills and lab reports remains pending.
- **Deployment (§§3, 13–14).** Deployment CORS settings, controlled schema migrations, and production privacy and clinical readiness checks are pending.

### Inconsistencies with the requirements

- **Schema auto-update is still enabled by default.** The demo-data runner requires active `dev`. Hibernate schema auto-update remains in base configuration. [application.properties](src/main/resources/application.properties)
- **PAT-02.** A missing nested contact object can fail in the controller instead of being rejected as invalid input. [PatientProfileUpdateRequest.java](src/main/java/com/patientportal/presentation/dto/request/PatientProfileUpdateRequest.java)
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
