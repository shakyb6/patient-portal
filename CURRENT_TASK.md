# Persist ResourceReservation in PostgreSQL

**Status** — Implemented and verified on 2026-12-09. All 30 focused tests and all 184 Maven tests passed with zero failures, errors, or skips.

## Objective

Persist the existing immutable `ResourceReservation` through its domain repository contract. The model already owns the reserve and release rules and links to Appointment by ID. The previous increment passed 23 reservation domain cases and all 177 Maven tests, including the existing PostgreSQL integration suites. [SPECIFICATION.md](SPECIFICATION.md) · [PROGRESS.md](PROGRESS.md)

## Implementation

1. **Restore domain state.** Add a framework-independent restoration factory that shares validation with the existing aggregate operations. Restore IDs, `TimeSlot`, the immutable `Map<ResourceType, String>`, and the reservation and optional release timestamps directly. Derive `RESERVED` or `RELEASED` from the release timestamp as the aggregate does today. Validate historical timestamps against each other and the stored slot.
2. **Map the aggregate relationally.** Add a separate JPA entity, Spring Data repository, mapper, and adapter under `infrastructure.persistence.postgres.reservation`, using the existing `entity`, `repository`, `mapper`, and `adapter` layout. Store reservation and appointment IDs on the reservation row and allocations in an `@ElementCollection` table keyed by reservation ID and resource type. Map `ResourceType` as a string and store the concrete resource ID as the map value. Use the existing embedded timestamp pattern with microseconds and a nanosecond remainder for slot start, slot end, reservation time, and optional release time. Use the release timestamp as the stored lifecycle state.
3. **Implement `save` and `findById`.** Map to the domain inside a read transaction so the resource collection is available. On insert, persist the complete snapshot. On update, keep the appointment ID, slot, resource assignments, and reservation timestamp fixed. Allow a release to be recorded once. An identical save is harmless, and an older reserved snapshot or a different release timestamp must be rejected once a release is stored.
4. **Protect updates with optimistic locking.** Use JPA `@Version` on the reservation row and follow the existing load, change, and save pattern within one transaction. Verify that two overlapping release transactions cannot overwrite each other. Keep the version in infrastructure.

## Scope

Use the existing domain repository methods. Scheduling, slot selection, availability and cross-booking checks, proposal matching, booking or cancellation coordination, and APIs are deferred. Verification used synthetic data and disposable PostgreSQL 18.6.

## Acceptance criteria

- [x] Both `RESERVED` and `RELEASED` round trip through PostgreSQL, preserving both IDs, the complete slot, single and multiple resource assignments, and the presence or absence of the release timestamp. Unknown IDs return an empty result.
- [x] Slot start and end, reservation time, and release time round trip at exact nanosecond precision. A historical reservation restores successfully, and the restoration factory rejects a persisted release timestamp before the reservation timestamp.
- [x] Loading, releasing, saving, and reloading the same reservation preserves its original booking fields and resource mappings. Repeated identical saves leave the stored result intact. Changes to immutable fields, stale reserved snapshots, and attempts to replace the release timestamp are rejected.
- [x] In two overlapping PostgreSQL transactions that load the same reserved row and attempt different releases, one commits and the other fails with an optimistic-lock conflict. Reloading returns the winning release with the original resource assignments.
- [x] The focused reservation tests and the full Maven suite passed with `APPOINTMENT_TEST_JDBC_URL` set to disposable PostgreSQL. [PROGRESS.md](PROGRESS.md)
