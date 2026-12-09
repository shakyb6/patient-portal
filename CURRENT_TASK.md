# Persist TriageAssessment in PostgreSQL

**Status** — Implemented and verified on 2026-12-09.

## Objective

Implement PostgreSQL storage behind the existing `TriageAssessmentRepository`. Keep the assessment immutable and preserve its lifecycle state, optional score, and ordered audit history. Follow the current Appointment persistence pattern without changing either aggregate's workflow. [SPECIFICATION.md](SPECIFICATION.md) · [PROGRESS.md](PROGRESS.md)

## Mapping

| Data | Mapping |
| --- | --- |
| Assessment | A separate `TriageAssessmentJpaEntity` with assessment ID as the primary key, an indexed appointment ID, status stored as an enum string, a nullable urgency score, and a JPA `@Version` field. Appointment is referenced by ID. Multiple assessments may reference the same appointment. |
| Result | Map a null score to an absent result. Map a stored score through `UrgencyScore` and `TriageResult`. Derive the urgency band after loading. A score of zero is a real result. |
| Audit history | Map a persistence-only audit embeddable through `@ElementCollection` and `@OrderColumn`. Store event and optional reason as enum strings and preserve each `Instant`. Keep sub-microsecond precision using the same timestamp-plus-remainder approach as Appointment. The list position preserves order even when timestamps are equal. |

## Implementation plan

1. Add `entity`, `mapper`, `repository`, and `adapter` packages under `infrastructure.persistence.postgres.triage`. Add the Spring Data JPA repository and implement the existing domain repository methods in the PostgreSQL adapter.
2. Add a framework-independent restoration factory for `TriageAssessment`. Rehydrate an immutable assessment from the stored state and exact audit history. Preserve the domain invariants and keep the public lifecycle methods for live transitions. Loading must never replay transitions or append audit events.
3. Use transactional reads while mapping audit history. For updates, follow Appointment's managed-entity pattern and require the load, domain transition, and save to run in the same transaction. Update the managed row and its audit collection so the version check rejects a competing writer instead of overwriting its state or history. Keep the JPA version in infrastructure. Detached read-then-save updates across transactions are outside this increment.
4. Add focused integration tests against disposable PostgreSQL with synthetic data. Reuse the existing `APPOINTMENT_TEST_JDBC_URL` test configuration and isolated schema approach. Run the new tests and the full Maven suite, then record results in [PROGRESS.md](PROGRESS.md).

## Constraints

- Keep the existing domain repository contract and the boundaries of Appointment and TriageAssessment. Use separate JPA classes and a mapper. Keep Spring and JPA out of the domain.
- Follow the current development schema approach for the new triage tables. Production migration tooling and backfill remain outside the increment.
- Keep the current audit fields only. Application orchestration, appointment routing changes, patient or staff APIs, scoring engines, and new clinical audit policy remain outside this increment.
- Follow [AGENTS.md](AGENTS.md) and wait for approval before modifying Java.

## Acceptance criteria

- [x] Create and load assessments through the existing domain repository. Unknown IDs produce empty results, and appointment lookup returns only assessments linked to that appointment, including multiple assessments when present.
- [x] Fresh transactions restore `IN_PROGRESS`, `PENDING_REVIEW`, `COMPLETED`, and `REFERRED` with the correct IDs, result, and audit history. Scoreless states remain scoreless, and a completed zero score round-trips and derives its band.
- [x] A start → pending review → retry → completion or referral history keeps its exact events, timestamps, and reason codes through save and reload. Equal timestamps retain insertion order and distinct sub-microsecond timestamps remain distinguishable.
- [x] A reloaded assessment still enforces its lifecycle rules. Updating it appends the intended event once. Reads leave stored state and audit history untouched.
- [x] In overlapping transactions the stale update fails with an optimistic-lock conflict and leaves no conflicting audit entries. The suite covers a change that appends audit entries while keeping the same status.
- [x] The full Maven suite passed all 122 cases with zero failures, errors, or skips. This includes 8 new triage repository tests against disposable PostgreSQL 18.6 and 2 new domain restoration cases. [PROGRESS.md](PROGRESS.md)
