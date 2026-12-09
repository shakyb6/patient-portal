# Refactor Appointment for Visit-Type Routing

**Status** — Proposed. Java implementation approval is pending.

## Objective

Refactor Appointment and submission validation to separate symptom-based requests from planned service bookings under [SPECIFICATION.md](SPECIFICATION.md) §7–9. Preserve the existing patient REST contract, ownership checks, and aggregate boundaries. This increment defines the domain routing and prerequisites for later scoring and system allocation.

## Verified baseline

- `AppointmentValidator` currently applies clinical-context, ML consent, and patient resource requirements to every visit type. `TriageConsent.isComplete()` requires both nullable flags to be true. External validation checks patient contact and clinic policy.
- `Appointment.startTriage()` requires `VALIDATED`. The existing referral and proposal transitions require `UNDER_TRIAGE`. Proposal compatibility currently uses the resource requirements supplied with the draft.
- `AppointmentDraftFields`, `AppointmentResponse`, and `UpdateAppointmentDraftCommand` already expose or carry optional symptom, clinical context, consent, and resource fields. PostgreSQL stores visit type, nullable consent flags, clinical data, and resource data with presence markers. The existing snapshot and mappings support incomplete drafts.

## Proposed requirements

| Visit path | Intake and validation | Routing after validation |
| --- | --- | --- |
| `CONSULTATION`, `FOLLOW_UP` | Collect symptoms, symptom duration, and clinical context. Apply the existing clinical-context checks for these types. Information confirmation is required. Affirmative ML consent is required at the ML-entry gate. | An eligible, consenting request may enter `UNDER_TRIAGE`. An approved clinical escalation may refer a symptom-based request independently of consent or score. The consent-declined or unanswered workflow remains open. |
| `LAB`, `IMMUNIZATION`, `PROCEDURE` | Collect applicable service-booking data and information confirmation. Symptoms, symptom duration, and clinical context are optional. Validate and preserve them when supplied. Apply approved service eligibility checks. ML consent is inapplicable. | Once validated and eligible, move directly from `VALIDATED` to `AWAITING_PROPOSAL` for system allocation. Skip ML states and create no assessment result or placeholder score, even when optional clinical data is supplied. |

- Keep common intake, patient contact, clinic-policy, and ownership checks. Missing intake or an unknown visit type cannot qualify for either path. For planned services, apply existing field and clinical consistency checks to supplied optional data without importing mandatory symptom-based fields. Preserve incomplete drafts and reference retention on correction.
- Keep submission focused on validation and retain the existing `VALIDATED` or `INVALID` response. Apply routing through a separate guarded transition. Invalid requests cannot enter ML or allocation. Planned bookings need no separate clinical clearance. Keep symptom-based referral available without adding a separate clinical safety screening component, clearance flag, or generic screening step.
- The system determines resource types and instances, duration, and slots for every visit type. Patient resource input stays optional and does not determine proposal compatibility. Test that proposal checks use system requirements and preserve booking invariants. Scheduler implementation is outside this increment.
- Preserve the five patient routes, DTO field names and shapes, and JWT and ownership behavior. Save and return optional symptom and clinical data through the existing models and mappings. Existing historical records remain readable with their original values.
- Persist visit type, consent and information confirmation separately, and existing lifecycle timestamps through the existing mappings. Apply ML consent only to consultation and follow-up. A consent value sent by a legacy client has no effect on planned-service validation or routing. Preserve null versus empty collections and optimistic locking. Future storage for additional eligibility, referral, or system-derived resource data requires separate approval.
- Keep Appointment, TriageAssessment, and ResourceReservation separate. Reuse the existing visit types, value objects, validators, DTOs, and persistence mappings. Keep route checks in the existing domain and service code. This task adds no routing abstraction, ML integration, screening component, scheduling engine, API, or schema change.

## Decisions to resolve before implementation

| Area | Open decision |
| --- | --- |
| Consent | Decide how an otherwise valid symptom-based request progresses when consent is unanswered or declined and what the patient sees. Both outcomes block ML entry. |
| Service eligibility | Identify the required booking data and approve each planned service's eligibility rules, where they are checked, and how a failed check is returned. |
| Clinical escalation | Approve who or what can refer a symptom-based request, the escalation triggers, and the handoff and resolution workflow. Preserve the existing referral capability while these details are decided. |
| Audit and persistence | Decide where to record routing, applicable service eligibility results, and referral events. Approve reason codes, actor or source, timestamps, access and retention, and any schema changes for system-derived resources. |

## Minimal implementation plan

1. Use the existing visit types to guard appointment transitions. Apply the existing field and clinical checks conditionally and separate information confirmation from the ML-entry consent gate.
2. Keep request and response DTOs compatible. Reuse existing mappings to round-trip supplied optional data and preserve historical values. Apply only approved eligibility checks and record any deferred behavior.
3. Add routing and validation tests for all five types. Run the existing HTTP and PostgreSQL suites with synthetic data and record results in [PROGRESS.md](PROGRESS.md).

## Acceptance criteria

- [ ] All five visit types retain common validation and require information confirmation. Incomplete drafts still round-trip. Valid and invalid submissions keep their existing statuses and error responses.
- [ ] Consultation and follow-up collect symptom fields and apply existing clinical-context validation. Only validated symptom-based requests with affirmative consent may enter ML. Declined and unanswered consent block ML entry.
- [ ] Each planned service passes with applicable booking data and optional symptom and clinical fields omitted. Valid supplied optional data survives save and reload, including partial clinical context and null versus empty collections. Invalid supplied fields or inconsistent clinical answers are reported. An approved eligibility failure blocks allocation.
- [ ] Each eligible and validated planned service can advance to system allocation without a clearance check, ML state, assessment result, or urgency score. Verify that optional clinical data and omitted, declined, or affirmative ML consent do not change that route. Invalid requests cannot be routed.
- [ ] A symptom-based request can be referred through the approved escalation path even without ML consent or a score. The implementation adds no separate screening component.
- [ ] System-determined resources, duration, and slots govern scheduling. Patient resource input does not decide proposal eligibility.
- [ ] API paths, DTO fields, JWT, and ownership checks remain compatible. PostgreSQL tests verify nullable consent, omitted and supplied symptom data for planned services, preserved historical values, and the relevant routing status using the existing mappings.
- [ ] Focused routing, HTTP, and PostgreSQL tests pass. Record results and any deferred decisions before closing the task.

Wait for approval under [AGENTS.md](AGENTS.md) before modifying Java.
