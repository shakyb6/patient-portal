# Redesign the patient and staff portals

**Status** — Implemented and verified. See [PROGRESS.md](PROGRESS.md#patient-and-staff-portal-redesign-verified-on-2026-12-16) for test results and before-and-after request counts. The earlier database-query proposal is deferred.

## Findings from the frontend review

| Area | Current implementation and opportunity |
| --- | --- |
| Shared layout | `App.tsx` uses one wrapping header for all authorized links. Appointment request details lose the highlighted section. Booking history uses a visual override for My appointments, which lacks the parent link's automatic current-page announcement. `index.css` already provides teal styling and focus treatment. Pages still repeat Bootstrap card, badge, and state markup with varying spacing. |
| Patient home and intake | `PatientDashboardPage.tsx` already loads five independent API resources in parallel. The welcome action lands on the request list, where a second action creates a draft. Dashboard summaries, pending actions, and request details can make the next step more prominent. `AppointmentDraftForm.tsx` presents the intake in one long form. `AppointmentRequestDetails.tsx` groups validation messages in a summary and uses similar badge styling across states. |
| Staff monitoring | `StaffDashboardPage.tsx` already uses server-side search, status and visit-type filters, and pagination. Its overview can display a card for each returned status, and recent results use stacked list rows. That layout makes comparing patients, booking times, statuses, and assigned resources cumbersome. `StaffAppointmentDetailPage.tsx` links directly back to the staff home, so returning via that link loses the last search, filters, and page. |
| Data fetching and feedback | Dashboard and records reads share `usePatientResource.ts` and abort stale requests. Booking and request lists implement their own loading and error markup. Staff counts already stay independent of filter and page changes. After a successful reschedule, `AppointmentRequestPage.tsx` waits for a best-effort read of the original appointment before navigating to the replacement. Staff attendance success reloads both appointment detail and triage. These paths merit measurement before changing the refresh behavior. |

## Proposed implementation

1. **Create a shared visual system and shell.** Use the existing teal accent with slate text, white surfaces, a light neutral background, and distinct semantic colors for success, attention, and errors. Set a system font stack, type scale, spacing, focus styles, and consistent Bootstrap button and input sizing in shared CSS. Reuse a small set of components for page headings, status badges, loading, empty, and error states. Use CSS and Bootstrap for a compact role-aware sidebar on wider screens and a keyboard-operable menu on mobile. Keep sign-out, skip-to-content, and route focus. Indicate the current section on detail pages, and give the two existing sign-in pages the same visual treatment.
2. **Simplify the patient portal.** Put **Request appointment**, the next confirmed visit, and items requiring action near the top of the dashboard. Evaluate a direct link to the existing new-draft action through an explicit user click with duplicate-click protection. Keep clickable summaries, appointment history, insurance status, recent notifications, and links to profile and records. Use clear next-action labels for drafts, invalid requests, active or expired proposals, scheduled visits, and referrals. Show progress from server status with branches for reviews, referrals, and terminal states. Keep the emergency guidance prominent and preserve its receipt.
3. **Clarify forms and booking actions.** Group draft fields by visit details, clinical information, preferences, and confirmation. Keep a single form, separate draft saving from submission, and retain conditional clinical fields, time presets, and clinic-local labels. Associate field errors with their controls where the server field keys map cleanly and keep a focusable summary for the rest. Give proposal deadlines, acceptance, alternatives, booking details, cancellation, and replacement review clear layouts. Apply the same form and state patterns to profile and insurance, and retain read-only bills and lab reports and the notifications feed.
4. **Make staff work easier to scan and resume.** Lead with a small set of actionable status counts. Keep all supported statuses accessible through the filter. Use a compact filter bar with the existing identifier search and clear/reset controls. Keep `q`, `status`, `visitType`, and `page` in the URL and restore that list view when returning from a detail. Present results in a semantic table with patient identity, reference, status, visit type, time, and resource assignments. Use labeled, stacked rows on narrow screens where the table would otherwise require excessive scrolling. Organize appointment detail around booking, available actions, and triage/audit history. Apply the shared patterns to office staff insurance review and the existing admin reminders and staff-monitoring entry point.
5. **Measure and simplify data work.** Capture browser request counts for patient home, staff home, filter/page changes, appointment actions, and return navigation using the same synthetic fixtures before and after. Keep required independent reads parallel. Skip filter submissions that leave the effective query and page unchanged, and keep counts separate from results. Evaluate removal of the original-booking read after a confirmed reschedule and of triage reads after attendance when the returned result and existing audit contract support it. Preserve fresh reads for stale revisions, unknown write outcomes, direct protected links, and post-mutation views that need updated server data. Reuse shared presentation and read-state logic where behavior matches. Profile list rendering on normal page sizes and separate filter controls or rows only where measurements show avoidable re-renders. Keep sensitive data scoped to the signed-in session; avoid persistent record caches and new state or UI libraries.

## Contracts to preserve

- Keep React, TypeScript, Bootstrap, Vite, the Axios client, and existing route URLs, API methods, query parameters, response shapes, and revision payloads. Keep `GET /api/auth/me` restoration, tab-scoped JWT storage and clearing, protected deep links, role boundaries, and patient data ownership. Staff and admin capabilities stay governed by the existing routes and API authorization.
- Keep the appointment APIs under `/api/patient/appointments` and `/api/staff/appointments`, the existing profile, records, and notification reads, staff insurance review, and admin reminder settings. Staff search continues to use appointment ID, request reference, or booking number through the existing contract.
- Preserve incomplete drafts, null versus empty fields, historical requests, exact saved preference values and revisions, information confirmation, and the separate consent and planned-service routes. Show triage scores and urgency bands only in authorized staff views. Preserve T5 guidance and its receipt call, proposal expiry, server-authorized actions, conflict recovery, and safe cancellation and rescheduling. Backend code, database queries, locking, model behavior, and appointment rules are outside this redesign.

## Verification after approval

- Run frontend lint, production build with TypeScript checking, and the existing auth browser regression. Add focused browser regressions for patient progress and booking actions, staff filter and pagination history, and one-call behavior for unchanged queries and single-click writes. Use synthetic fixtures and run relevant Maven API tests for appointment, records, and JWT contracts against disposable PostgreSQL where applicable.
- Verify both portals at 320px, tablet, and desktop widths with long names and references. Check keyboard-only navigation, visible focus and route focus, contrast for text and controls, current navigation indicators, table headings or mobile row labels, and announced loading and errors. Verify empty, partially failed, and retry states with real data kept separate from fixtures.
- Verify draft creation and resumption, conditional inputs and consent, invalid submission and correction, T5 guidance, proposal response and expiry, booking history, cancellation and rescheduling, conflict recovery, staff triage retry and attendance, insurance decisions, and admin reminder settings. Confirm patient views omit scores and bands and role-denied routes remain protected.
- Compare before and after network traces on the same flows and document which reads were removed and which are required for freshness. Record test results and remaining limitations in `PROGRESS.md`.

---

## Deferred future work — Batch the database reads used by appointment slot generation

**Status** — Deferred. The baseline and earlier proposal are retained for future review.

### Current query path

`SlotGenerationService` loads active clinicians and facilities, then queries active rooms once per facility. It scans each start time and calls `ResourceAvailabilityService.isAvailable()` for candidate clinicians, facilities, and rooms. Each call asks repositories for active resource and schedule data. For exclusive resources, it queries active reservations for that resource across all dates and filters overlaps in Java. Hibernate can reuse entity lookups within the transaction, but the repeated reservation queries still execute, and reading schedules or allocations can initialize additional collections. [Slot generation](src/main/java/com/patientportal/application/appointment/SlotGenerationService.java) · [Availability checks](src/main/java/com/patientportal/domain/resource/service/ResourceAvailabilityService.java) · [Reservation query](src/main/java/com/patientportal/infrastructure/persistence/postgres/reservation/repository/ResourceReservationJpaRepository.java)

### PostgreSQL baseline

Measured the current generator using PostgreSQL 18.6 and synthetic fixtures with two facilities, four rooms, two doctors, two nurses, a confirmed reservation, a live hold, an elapsed hold, an out-of-window reservation, and a patient time block. Each case requests one proposal and uses a fixed clinic clock, one warm-up, and three measured calls in fresh read transactions. Counts use Hibernate prepared statements. Wall-clock time includes the generator call and transaction overhead. Database setup, scoring, hold writes, and confirmation are outside the timed calls.

| Search | SQL statements per call | Wall-clock samples | Median |
| --- | ---: | --- | ---: |
| Same-day consultation | 114 | 244, 482, 485 ms | 482 ms |
| Seven-day preference-ranked procedure | 743 | 691, 472, 598 ms | 598 ms |
| Earliest consultation over the 90-day horizon | 7,275 | 4,949, 3,236, 3,535 ms | 3,535 ms |

Local timing is descriptive. Repeat the saved baseline fixture from `target/SlotQueryBaseline.java` after implementation and report before and after statement counts, samples, medians, and selected proposals. Keep the fixture and measurement procedure reproducible alongside the regression verification.

### Proposed changes

1. Reuse the active clinician and facility records already discovered. Fetch active rooms for the selected facilities in one query. Load the schedules and working periods for the candidate resource references in a batch. Group by resource type and ID so identical IDs for different resource types cannot share availability.
2. Fetch blocking reservations and allocations in one bounded query or a small number of bulk queries for the candidate exclusive resources and the effective search range. Include confirmed reservations, historical reserved rows, and applicable live holds. Preserve exact overlap boundaries and the stored timestamp precision. A coarse SQL time filter may include boundary rows for the domain overlap check to resolve.
3. Build a fresh in-memory availability view per search attempt. Reuse the existing clinic-hours, full-slot coverage, overlap, and hold-expiry rules and preserve candidate ordering and ranking. Keep the patient and resource locks, contention retries, and the final live `canBook()` checks before holding or confirming a proposal. Reuse the existing repository interfaces and adapters with focused additions. [Hold and live recheck](src/main/java/com/patientportal/application/appointment/ProposalHolds.java) · [Confirmation](src/main/java/com/patientportal/application/appointment/AppointmentBookingService.java)

### Regression and measurement criteria

- Compare exact candidate IDs, resource assignments, order, and times for preference-ranked and earliest searches. Retain same-day urgent routing and referral when no candidate exists. Cover shared facilities, clinic hours, working-period gaps, inactive resources, confirmed patient overlaps and live patient holds.
- Cover live, expired, released, and out-of-window reservations, historical reserved rows, adjacent slots, and stored fractional timestamps. Include PostgreSQL coverage for the bulk queries and the existing contention, hold-expiry, and final-confirmation paths.
- Repeat the three measured cases with identical data, warmed runs, and one result. Verify that statements decrease and that extending the search range with the same catalog does not produce statement counts proportional to the number of candidate start times. Record elapsed times as observations and keep wall-clock thresholds out of automated tests.
- Run relevant Maven scheduling, availability, appointment API, and PostgreSQL regression tests. Record measured before and after results in `PROGRESS.md`.

Revisit the proposal as a separate task before implementing query changes or new database regression tests.
