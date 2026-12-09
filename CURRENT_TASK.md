# Define the ResourceReservation Aggregate

**Status** — Implemented and verified on 2026-12-09. All 23 focused domain cases and all 177 Maven tests passed with zero failures, errors, or skips.

## Objective

Add a separate, framework-independent `ResourceReservation` aggregate, a domain repository interface, and unit tests. This increment covers the reservation lifecycle in SCH-02 and the release operation needed by LIFE-01 and LIFE-02. [SPECIFICATION.md](SPECIFICATION.md) · [PROGRESS.md](PROGRESS.md)

`Appointment.confirm` already stores one reservation ID. `AppointmentProposal` carries the slot and selected doctor, nurse, room, and facility IDs. Keep both models and the existing appointment transitions intact. A reservation represents the resources allocated together for one appointment and one slot.

## Domain model and invariants

- Put the aggregate and its repository interface in the domain layer, following the package structure used by TriageAssessment. Link to Appointment by ID and identify concrete resources by ID.
- Reuse `TimeSlot` for the reservation interval and `ResourceType` for the existing resource categories. Store selected IDs in an immutable `Map<ResourceType, String>` with at most one ID per type, matching the shape of the current proposal. `ResourceRequirements` continues to describe required types. Matching those requirements and the accepted proposal belongs to booking coordination.
- `reserve` creates a `RESERVED` reservation. Require nonblank reservation and appointment IDs, a non-null slot, at least one resource, non-null types, nonblank resource IDs, and a non-null reservation timestamp. Use `TimeSlot.isFuture` to require reservation strictly before the slot starts. Use caller-supplied `LocalDateTime` values, consistent with Appointment.
- `release` transitions `RESERVED` to terminal `RELEASED`. Require a release timestamp at or after the reservation timestamp. A second release is rejected and cannot replace the original timestamp. The released result retains the same IDs, time slot, resource assignments, and reservation timestamp. Keep the aggregate immutable so callers cannot alter a reservation after creation.
- Define `ResourceReservationRepository` with `save(ResourceReservation)` and `findById(String)` returning an `Optional`. Use the existing reservation ID on Appointment for future lookup. Defer additional queries until a use case needs them.

## Scope

Defer persistence and repository adapters, scheduling and slot selection, resource availability and cross-booking conflict checks, proposal matching and appointment confirmation, cancellation and rescheduling coordination, and APIs. Appointment retains its own cancellation cutoff.

## Acceptance criteria

- [x] Domain tests cover successful reservation of one or multiple resource types for a valid future slot. The reservation starts in `RESERVED` with the supplied IDs, slot, assignments, and creation timestamp, and has no release timestamp.
- [x] Tests reject missing or blank identifiers, missing slots, timestamp omissions, reservations at or after slot start, null or empty allocations, null resource types, and null or blank resource IDs.
- [x] Tests verify the aggregate copies the supplied map and exposes immutable assignments.
- [x] Tests verify that releasing at or after reservation time preserves all booking details and records the release timestamp. Earlier releases and repeated releases are rejected, and the original reserved object stays unchanged.
- [x] The repository contract compiles with no adapter. The focused tests and full Maven suite passed, including existing PostgreSQL integration tests against disposable PostgreSQL 18.6. [PROGRESS.md](PROGRESS.md)
