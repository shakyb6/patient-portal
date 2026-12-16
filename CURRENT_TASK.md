# Show patient identity on staff appointment screens

**Status** — Implemented. Verification results are recorded in [PROGRESS.md](PROGRESS.md#patient-identity-on-staff-appointment-screens).

## Objective

Show the patient's full name and patient ID on recent appointments, filtered or paginated appointment results, and appointment details for authorized office staff and administrators. Use the patient ID already attached to the appointment and the current full name from the patient record. [Specification baseline](SPECIFICATION.md#15-implementation-baseline-and-sequence)

## Verified baseline

- `StaffDashboardPage` uses the same paginated `GET /api/staff/appointments` response for Recent appointments and filtered results. `GET /api/staff/appointments/dashboard` supplies counts separately.
- `StaffAppointmentMonitoringService` enforces staff access and delegates to the existing submitted-appointment search. `AppointmentSummary` omits the patient ID even though the appointment and PostgreSQL row already contain it. Staff details currently reuse the shared summary DTO inside `StaffAppointmentResponse`.
- `PatientRepository` supports single-ID lookup. Its PostgreSQL adapter already uses a Spring Data repository that supports `findAllById`. The React detail page replaces its saved details with the triage retry response and reloads details after attendance.
- The previous local FastAPI integration and its verification results are recorded in [PROGRESS.md](PROGRESS.md#spring-boot-fastapi-triage-integration-verified-for-local-demos).

## Implementation

1. Carry the existing patient ID through the internal `AppointmentSummary` and its domain and PostgreSQL mappers. Keep the aggregate reference as an identifier and leave the database schema and appointment query unchanged.
2. Add a bulk ID lookup to the existing `PatientRepository` port. Implement it through `PatientJpaRepository.findAllById` and the existing mapper. Support the in-memory adapter and existing test fixtures. In the monitoring service, retrieve the appointment page first, collect its distinct patient IDs, and use one bulk lookup for a nonempty page. Map by ID and keep the original appointment order and pagination metadata. For a single authorized detail or retry response, use the existing single-ID lookup. The counts endpoint needs no patient lookup.
3. Add `patientId` and `patientName` to the existing staff appointment item and nested appointment detail JSON. Extend the existing summary mapping with an explicit staff path. Patient responses omit these fields. When a patient lookup has no match, keep the appointment row and its known patient ID, leave the name absent, and display “Name unavailable.” Keep the existing resource names, lifecycle data, and triage and safety audit fields.
4. Extend the staff TypeScript types and render labeled name and ID in the shared recent and filtered list row and on the detail page. Reuse the existing list and detail requests. Keep navigation, search by appointment identifiers, filters, pagination, triage retry, and attendance behavior. Leave the existing patient-facing endpoints and triage-only response unchanged.

## Acceptance criteria

- Office staff and administrators see the correct current name and patient ID on recent appointments, filtered results, and detail. Appointment ID, patient ID, and booking number retain their existing meanings. Triage retry keeps the identity visible and attendance refresh still works.
- A PostgreSQL integration test verifies that repeated patient IDs on a page are deduplicated, off-page IDs are excluded from the bulk lookup, and empty pages and dashboard counts skip patient lookup. Existing filters, ordering, totals, and page boundaries are preserved.
- Submitted records remain visible if the name is unavailable. The UI shows the known patient ID and the name fallback. Patient tokens receive the existing authorization denial on staff routes. Current drafts remain hidden from staff and patient-facing responses keep their existing shape.
- Run the focused appointment API and PostgreSQL tests, frontend lint and build, and a browser check of recent, filtered, and detail views, including a long name or ID and the missing-name fallback. Record verified results in `PROGRESS.md`.

## Scope

Use the existing APIs, repository and DTOs. Changes to patient search, profile management, schema, role policies, appointment state transitions, and triage workflows are outside this task.
