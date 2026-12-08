# Expose Patient Appointment Requests over REST

**Status** — Implemented and verified on 2026-12-08.

## Prerequisite verification

Appointment request validation is complete at the application-service level. `submitRequest()` checks ownership and active patient-account eligibility, runs both validators, and persists either `VALIDATED` or `INVALID` with the validation errors. The owner can reopen an invalid request, correct it, and resubmit with the same reference. The existing domain guard rejects triage for invalid requests.

The appointment submission and correction workflow was verified against disposable PostgreSQL 18.6. [SPECIFICATION.md](SPECIFICATION.md) records the completed validation and REST work. Doctor availability, scheduling, and historical `SUBMITTED` requests remain outside this increment.

## Objective

Expose the existing patient-owned request workflow described in SPECIFICATION.md §7 (APT-01–06) and follow the API rules in §13. Patients can create, read, edit, submit, and reopen one request at a time.

## HTTP contract

All routes require the existing JWT bearer authentication and the `PATIENT` role.

| Method and path | Application service | Success response |
| --- | --- | --- |
| `POST /api/patient/appointments` | `createDraft` | `201 Created` with a `Location` header and the new `DRAFT` response. No request body is needed. |
| `GET /api/patient/appointments/{id}` | `getMyAppointment` | `200 OK` with the patient's request and its current status. |
| `PUT /api/patient/appointments/{id}` | `updateDraft` | `200 OK` with the updated draft. The body replaces the editable draft fields and may be incomplete. |
| `POST /api/patient/appointments/{id}/submit` | `submitRequest` | `200 OK` with `VALIDATED` or `INVALID`. An invalid submission is saved and the response includes its field errors. |
| `POST /api/patient/appointments/{id}/reopen` | `reopenDraft` | `200 OK` with the reopened `DRAFT`, the same reference, and cleared validation errors. |

## Requirements and constraints

- Add a thin controller that passes `@AuthenticationPrincipal AuthenticatedUser` to `AppointmentRequestService`. Derive ownership from that principal. Requests accept no patient ID or account ID as the owner.
- Map the draft request DTO to the existing `UpdateAppointmentDraftCommand` and its five input groups: intake, clinical context, preferences, resource requirements, and triage consent. Preserve missing values and the distinction between null and empty collections. Keep submission validation in the existing validators.
- Map the aggregate to a patient-facing response DTO with the appointment ID, status, request reference, creation/update/submission timestamps, editable draft fields, and validation errors as field/message pairs. Expose no JPA entities or internal persistence details.
- Reuse `ApiErrorResponse` for application errors. Use `400` for malformed or structurally invalid draft input, `401` for missing or invalid JWT authentication, `403` for access denial or a missing patient role, and the same `404` for missing and other-patient requests. Use `409` for disallowed lifecycle changes or optimistic-lock conflicts. Keep exception handling specific to these known cases.
- Preserve the aggregate, transactions, ownership checks, validators, and PostgreSQL mappings. Keep this increment to the five routes. Appointment lists and history, staff APIs, proposals, AI triage, and reservations belong to later increments.
- Follow [AGENTS.md](AGENTS.md). Wait for approval before changing implementation code. Verify with synthetic data and disposable PostgreSQL.

## Implementation

1. Add the request and response DTOs and a controller that delegates to the five existing service methods.
2. Add targeted appointment error mappings alongside the existing API error handling. Reuse the JWT security chain and the existing patient route rule.
3. Add focused HTTP acceptance tests with bearer tokens. Run them and the existing PostgreSQL suite through `mvn test` with `APPOINTMENT_TEST_JDBC_URL` set, then record the results in PROGRESS.md.

## Acceptance criteria

- [x] An authenticated patient can create a draft, follow its `Location`, read it, and replace its editable fields. Incomplete and null-versus-empty values survive a read after saving.
- [x] Valid submission returns `VALIDATED`. Invalid submission returns `INVALID` with field errors, and a later GET returns the saved status and errors.
- [x] The owner can reopen, correct, and resubmit an invalid request. Reopening clears errors and correction preserves the reference.
- [x] Missing or invalid JWTs receive `401`. A valid non-patient token receives `403`. A second patient receives the same `404` as for a missing request when reading, editing, submitting, or reopening another patient's request. Denied writes leave the stored request unchanged.
- [x] Malformed or structurally invalid draft input receives `400`. Illegal transitions and optimistic-lock conflicts receive `409`.
- [x] The new HTTP tests and existing PostgreSQL and authentication suites passed without skips.

## Verification

`mvn test` passed all 47 cases with zero failures, errors, or skips. This includes 12 appointment HTTP cases and 17 appointment integration cases against disposable PostgreSQL 18.6, plus 14 JWT and 4 demo-profile cases. The HTTP tests use signed bearer tokens and mocked identity repositories. They inject an optimistic-lock exception to verify the HTTP response, and the repository suite verifies a real concurrent update conflict. [Appointment HTTP tests](src/test/java/com/patientportal/infrastructure/persistence/postgres/appointment/PatientAppointmentApiTest.java)
