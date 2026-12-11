# Optional Doctor and Facility Selection

**Status** — Implemented and verified on 2026-12-11.

## Objective

Let patients choose optional doctor and facility preferences when editing an appointment request. Show active doctors as `Name — Specialization`. Show the names of assigned resources in proposals and booking details. Reuse `preferredDoctorId`, `preferredFacilityId`, and the existing scheduling rules. [SPECIFICATION.md](SPECIFICATION.md#7-appointment-request-apt) · [PROGRESS.md](PROGRESS.md)

## Verified baseline before implementation

- `Staff`, `StaffJpaEntity`, and `StaffMapper` currently have no specialization field. `StaffRepository.findActiveByType(StaffType.DOCTOR)` already returns active doctors through the PostgreSQL adapter.
- The patient draft DTO, PostgreSQL appointment mapping, and React draft state already carry `preferences.preferredDoctorId` and `preferences.preferredFacilityId`. `AppointmentDraftForm` has neither picker. `FacilityRepository.findActive()` already returns active facilities.
- `SlotGenerationService` already ranks suitable proposals by facility and doctor preference and can return alternatives. Consultations, follow-ups, and procedures use doctors. The system assigns nurses, rooms, and all other required resources according to the existing visit and availability rules.
- The stored proposal already contains the assigned facility, room, doctor, and nurse IDs as applicable. The patient slot DTO exposes the facility, doctor, and nurse IDs, and the current UI displays those IDs. Booking details reuse the same slot DTO.

## Implementation

1. **Specialization.** Store optional specialization text on the existing `Staff` model and a nullable PostgreSQL column. Treat blank values as absent. The dev initializer supplies synthetic specializations for new demo doctors and fills missing values only for existing doctors with matching fixture IDs, emails, and staff types.
2. **Patient doctor list.** Add `GET /api/patient/doctors` behind the current JWT patient authorization and holder verification. Reuse `findActiveByType(DOCTOR)` in a small read-only application service. Return only `doctorId`, `fullName`, and nullable `specialization` in a dedicated DTO. Sort by name, then ID. Return an empty array when there are no active doctors.
3. **Patient facility list.** Add `GET /api/patient/facilities` under the same JWT and patient-holder checks. Reuse `FacilityRepository.findActive()` in the read-only catalog service. Return only `facilityId` and `name`, sorted by name and then ID. Return an empty array when there are no active facilities.
4. **Draft pickers.** Extend the existing appointment draft form and Axios client. Offer a facility picker for all visit types, with `Any available facility` as the unset choice. Offer the doctor picker for visits that use a doctor. Display `Name — Specialization`, with `Specialization not listed` for missing values, and offer `Any available doctor`. Each picker writes or clears only its existing preference ID through the normal draft update. Explain that selections are preferences and the proposal depends on availability. The system continues to assign nurses and rooms automatically.
5. **Existing drafts and request handling.** Restore saved selections by ID. If a saved resource is absent from a successfully loaded list, show that preference as unavailable and let the patient clear or replace it. Preserve the saved IDs and unrelated draft fields when a list fails to load or the doctor picker is hidden. Allow saving without the catalog and offer retry for failed reads.
6. **Assigned resource names.** Add optional `facilityName`, `doctorName`, `nurseName`, and `roomName` to the existing patient proposal and booking slot responses. Resolve names from the actual assigned IDs through the existing Facility, Staff, and Room repositories after the appointment ownership check. Use ID lookups for historical bookings so inactive resources still display their names when available. Reuse enrichment for patient detail and summaries that include slots, and resolve repeated IDs once per response. Keep existing IDs and stored proposal data intact. The frontend displays returned names on proposal and booking details, including reschedule comparisons. If a name cannot be resolved, use the known resource reference or a neutral fallback, and omit resources that were never assigned.

Use the existing aggregates and scheduling logic. Specialization is display information. Specialty matching, specialization filters, clinician management endpoints, and patient selection of nurses or rooms are outside this task.

## Acceptance criteria

- [x] PostgreSQL reads null and populated specializations. The dev seed fills only matching demo rows with missing values and preserves custom specializations and inactive status.
- [x] The catalogs use active resource queries and stable ordering. JWT tests verify HTTP 401 and 403, and API tests cover empty doctor options and the response fields.
- [x] Browser checks verify saved and unavailable selections, independent clearing, failed catalog retry, hidden doctor preferences, and exact preservation of stored time values.
- [x] Existing scheduling, booking, and availability tests pass. A browser booking exercises automatic nurse and room assignment.
- [x] API and browser checks verify assigned resource names in owned proposals and bookings. A focused API rerun verifies names on inactive assignments and cross-patient denial. Reschedule comparisons use the same slot display.
- [x] Frontend lint and build passed. The full Maven suite passed 436 tests with zero failures, errors, or skips using disposable PostgreSQL 18.6. [PROGRESS.md](PROGRESS.md)

The existing time preset and custom time controls retain their behavior. [AGENTS.md](AGENTS.md)
