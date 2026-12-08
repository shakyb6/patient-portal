# Complete Appointment Request Validation

**Status** — Implemented and verified on 2026-12-08.

## Objective

Finish the appointment submission service so a patient's draft is saved as `VALIDATED` or `INVALID`. This increment implements the submission requirements in [SPECIFICATION.md](SPECIFICATION.md). Verified progress is recorded in [PROGRESS.md](PROGRESS.md).

## Requirements

- Apply SPECIFICATION.md §7, APT-04 through APT-06 and the existing submission rules in §7.1.
- Accept submissions only for a draft owned by the authenticated patient. Reload the account by ID and verify that it is active, belongs to the same patient, and still grants the PATIENT role.
- Run both existing validations. The aggregate validates the draft data. The domain validation service checks the patient record and contact information, clinic hours, and booking window. Keep the current provisional clinic policy.
- Transition to `VALIDATED` when both checks pass. If either fails, transition to `INVALID` and persist all applicable errors from both checks.
- Assign a request reference on first submission and retain it when an invalid draft is reopened, corrected, and resubmitted. Clear previous validation errors on reopening.
- Keep invalid requests ineligible for triage under the aggregate's existing transition rules.

## Constraints

- Follow [AGENTS.md](AGENTS.md). Propose the implementation and wait for approval before changing application code.
- Keep `Appointment` as the aggregate root and reuse its existing transition methods and validators. Preserve the transactional write boundary, optimistic locking, and PostgreSQL mappings.
- Scope this increment to the existing Java submission and correction use cases. Appointment HTTP endpoints, AI triage, resource availability, and reservations are separate increments.
- Leave previously persisted `SUBMITTED` requests for a separate decision. This increment defines the outcome of new submissions and correction flows through the existing service.
- Use synthetic data and a disposable PostgreSQL database for verification.

## Acceptance Criteria

- [x] An active patient submits their valid draft through `AppointmentRequestService`. The returned request and a fresh PostgreSQL read both show `VALIDATED`, with a request reference and an empty validation-error list.
- [x] A submission with internal errors, external errors, or both is saved as `INVALID`. A fresh PostgreSQL read contains every applicable field error, including errors from both validators when both fail.
- [x] The owner can reopen an invalid request, correct it, and resubmit successfully. Reopening clears old errors and resubmission retains the original request reference.
- [x] Submission is denied for another patient, a non-patient principal, and an account that is missing, locked, disabled, belongs to a different holder, has a non-patient holder type, or lacks the PATIENT role. The saved draft remains unchanged in each case.
- [x] The service rejects resubmission of a `VALIDATED` request under the existing draft-only guard. An `INVALID` request cannot enter triage under the existing domain guard.
- [x] All acceptance and existing persistence cases passed with `APPOINTMENT_TEST_JDBC_URL` set. The verified results are recorded in PROGRESS.md.

## Verification

`mvn test` ran 17 tests against disposable PostgreSQL 18.6 using synthetic data. All 17 passed, including 12 new acceptance cases and the 5 existing integration cases. The tests use PostgreSQL for appointments and mock the account and patient repositories. [PostgresAppointmentRepositoryTest.java](src/test/java/com/patientportal/infrastructure/persistence/postgres/appointment/PostgresAppointmentRepositoryTest.java)
