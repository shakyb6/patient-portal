# Optional Doctor Selection

**Status** — Proposed. Implementation approval is pending.

## Objective

Let a patient optionally choose a preferred doctor when editing an appointment request. Show active doctors as `Name — Specialization` and include `Any available doctor`. Reuse the existing `preferredDoctorId` and scheduling rules. [SPECIFICATION.md](SPECIFICATION.md#7-appointment-request-apt) · [PROGRESS.md](PROGRESS.md)

## Verified baseline

- `Staff`, `StaffJpaEntity`, and `StaffMapper` currently have no specialization field. `StaffRepository.findActiveByType(StaffType.DOCTOR)` already returns active doctors through the PostgreSQL adapter.
- The patient draft DTO, PostgreSQL appointment mapping, and React draft state already carry `preferences.preferredDoctorId`. `AppointmentDraftForm` has no doctor picker.
- `SlotGenerationService` already prioritizes the preferred doctor when suitable and available. It checks the existing resource and slot rules and can fall back to another doctor. Under the current visit rules, consultations, follow-ups, and procedures use a doctor.

## Proposed implementation

1. **Specialization.** Add optional specialization text to the existing `Staff` model, mapper, and a nullable column on the existing PostgreSQL `staff` table. Trim supplied text and treat missing or blank values as absent. Preserve existing constructor callers, staff types, scheduling references, and old rows. Give newly seeded dev doctors synthetic specializations while preserving existing fixture rows.
2. **Patient doctor list.** Add `GET /api/patient/doctors` behind the current JWT patient authorization and holder verification. Reuse `findActiveByType(DOCTOR)` in a small read-only application service. Return only `doctorId`, `fullName`, and nullable `specialization` in a dedicated DTO. Sort by name, then ID. Return an empty array when there are no active doctors.
3. **Draft picker.** Extend the existing appointment draft form and Axios client. Show the optional picker for visits that use a doctor. Display `Name — Specialization`, using `Specialization not listed` for an active doctor whose field is absent. Select `Any available doctor` by default for an unset preference. Choosing it clears only `preferredDoctorId` to null. Choosing a doctor saves that doctor's ID through the existing draft update. Explain that this is a preference and the proposed doctor depends on availability.
4. **Existing drafts and request handling.** Restore a saved selection by ID. If the doctor is absent from a successfully loaded list, show the saved preference as unavailable and let the patient clear or replace it. Keep unrelated draft fields and the saved doctor ID intact when the list fails to load or when the field is hidden. Allow saving without the catalog, and show a retry for the failed read.

Use the existing Staff aggregate and scheduling logic. Specialization is display information. Specialty matching, specialization filters, and clinician management endpoints are outside this task.

## Acceptance criteria

- [ ] PostgreSQL round-trips specialization and can read existing staff rows with null specialization. Existing staff constructors and active/inactive behavior still work.
- [ ] The doctor API returns only active doctors in stable order, including active rows with missing specialization. It returns an empty array when appropriate and exposes no email or account data. Verify HTTP 401 without valid authentication and HTTP 403 for authenticated users without the patient role.
- [ ] The form displays the doctor labels and `Any available doctor`, restores an existing selection, and saves or clears only `preferredDoctorId`. Verify empty and failed catalog states, a saved doctor who is no longer active, and a visit that uses no doctor.
- [ ] Existing scheduling still prefers an eligible, available doctor and falls back when that doctor is unavailable. Verify PostgreSQL persistence, JWT/API tests, frontend lint and build, and a browser check using synthetic data. Record verified results in PROGRESS.md after implementation.

Wait for approval before changing Java, database mappings, or frontend code. [AGENTS.md](AGENTS.md)
