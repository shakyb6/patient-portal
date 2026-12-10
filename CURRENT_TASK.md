# Connect Patient Submission to Automatic Triage and Proposals

**Status** — Implemented and verified on 2026-12-10. All 109 focused tests and all 346 Maven tests passed with zero failures, errors, or skips.

## Verified gap

Before this increment, an eligible consultation or follow-up stopped at `VALIDATED` until triage was started internally. The authenticated submit path now starts triage automatically for these requests and returns the final saved status. [AppointmentRequestService.java](src/main/java/com/patientportal/application/appointment/AppointmentRequestService.java) · [AppointmentTriageService.java](src/main/java/com/patientportal/application/triage/AppointmentTriageService.java)

## Implementation

1. **Connect the existing services after validation.** Keep the existing patient identity, active-account, ownership, and validation checks before any triage or scheduling work. After successful validation, call triage for `CONSULTATION` and `FOLLOW_UP` only with affirmative ML consent and confirmed information. Unanswered consent leaves the request `VALIDATED`. Declined consent keeps the existing clinical referral. Invalid requests continue to persist field errors. `LAB`, `IMMUNIZATION`, and `PROCEDURE` keep their direct proposal path and bypass assessments and scoring.
2. **Share the same appointment and transaction.** Reuse the triage service's start logic and domain guards with the freshly validated appointment already loaded by submission. Keep the existing ID-based start and retry entry points. Let triage persist the assessment and final appointment state in the existing transaction so the submit response reflects the result of scheduling or referral. Preserve duplicate prevention and optimistic locking. Unexpected failures roll back the submission and its downstream writes.
3. **Keep existing outcomes and privacy.** Reuse the current mock engine, visit-type-only input, scheduling policy, and automatic proposal service. Expected engine failure or invalid output persists the pending-review state and audit reason. ROUTINE and SOON retain their ranking rules and stay `AWAITING_PROPOSAL` when no option is available. URGENT remains same-day only and is referred when the search succeeds with no suitable slot. EMERGENCY is referred directly. A suitable candidate is saved as `AWAITING_PATIENT_RESPONSE`. The existing patient response exposes the proposal to its owner and omits the triage score, band, and audit history. [SPECIFICATION.md](SPECIFICATION.md#8-ml-triage-and-clinical-escalation-tri)

## Acceptance criteria

- [x] Through the authenticated patient submit route, a valid consenting consultation and follow-up each create one completed assessment. When a suitable slot exists, the submit response and subsequent owned GET show the saved proposal and `AWAITING_PATIENT_RESPONSE`.
- [x] Invalid input, unanswered consent, and declined consent preserve their respective outcomes without creating assessments. Planned services bypass assessment lookup and scoring. Unauthorized submissions trigger no triage or scheduling work.
- [x] Tests cover expected engine failure, invalid score, ordinary no-slot results, urgent same-day availability and referral, and emergency referral. Pending and referred responses omit the proposal and preserve the assessment and audit rules.
- [x] Repeated or competing submissions preserve one assessment and proposal. A failed PostgreSQL write rolls back the submission, assessment, and proposal together.
- [x] Patient responses exclude triage scores, bands, and audit history and require ownership. All 109 focused cases and all 346 Maven tests passed with disposable PostgreSQL 18.6. [PROGRESS.md](PROGRESS.md)

## Scope

Trained ML integration, booking, reservation writes, notifications, staff monitoring, background jobs, and production clinical policy remain outside this increment. Verification used synthetic data.
