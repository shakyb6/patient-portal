# Batch the database reads used by appointment slot generation

**Status** — Proposed. Awaiting approval.

## Current query path

`SlotGenerationService` loads active clinicians and facilities, then queries active rooms once per facility. It scans each start time and calls `ResourceAvailabilityService.isAvailable()` for candidate clinicians, facilities, and rooms. Each call asks repositories for active resource and schedule data. For exclusive resources, it queries active reservations for that resource across all dates and filters overlaps in Java. Hibernate can reuse entity lookups within the transaction, but the repeated reservation queries still execute, and reading schedules or allocations can initialize additional collections. [Slot generation](src/main/java/com/patientportal/application/appointment/SlotGenerationService.java) · [Availability checks](src/main/java/com/patientportal/domain/resource/service/ResourceAvailabilityService.java) · [Reservation query](src/main/java/com/patientportal/infrastructure/persistence/postgres/reservation/repository/ResourceReservationJpaRepository.java)

## PostgreSQL baseline

Measured the current generator using PostgreSQL 18.6 and synthetic fixtures with two facilities, four rooms, two doctors, two nurses, a confirmed reservation, a live hold, an elapsed hold, an out-of-window reservation, and a patient time block. Each case requests one proposal and uses a fixed clinic clock, one warm-up, and three measured calls in fresh read transactions. Counts use Hibernate prepared statements. Wall-clock time includes the generator call and transaction overhead. Database setup, scoring, hold writes, and confirmation are outside the timed calls.

| Search | SQL statements per call | Wall-clock samples | Median |
| --- | ---: | --- | ---: |
| Same-day consultation | 114 | 244, 482, 485 ms | 482 ms |
| Seven-day preference-ranked procedure | 743 | 691, 472, 598 ms | 598 ms |
| Earliest consultation over the 90-day horizon | 7,275 | 4,949, 3,236, 3,535 ms | 3,535 ms |

Local timing is descriptive. Repeat the saved baseline fixture from `target/SlotQueryBaseline.java` after implementation and report before and after statement counts, samples, medians, and selected proposals. Keep the fixture and measurement procedure reproducible alongside the regression verification.

## Proposed changes

1. Reuse the active clinician and facility records already discovered. Fetch active rooms for the selected facilities in one query. Load the schedules and working periods for the candidate resource references in a batch. Group by resource type and ID so identical IDs for different resource types cannot share availability.
2. Fetch blocking reservations and allocations in one bounded query or a small number of bulk queries for the candidate exclusive resources and the effective search range. Include confirmed reservations, historical reserved rows, and applicable live holds. Preserve exact overlap boundaries and the stored timestamp precision. A coarse SQL time filter may include boundary rows for the domain overlap check to resolve.
3. Build a fresh in-memory availability view per search attempt. Reuse the existing clinic-hours, full-slot coverage, overlap, and hold-expiry rules and preserve candidate ordering and ranking. Keep the patient and resource locks, contention retries, and the final live `canBook()` checks before holding or confirming a proposal. Reuse the existing repository interfaces and adapters with focused additions. [Hold and live recheck](src/main/java/com/patientportal/application/appointment/ProposalHolds.java) · [Confirmation](src/main/java/com/patientportal/application/appointment/AppointmentBookingService.java)

## Regression and measurement criteria

- Compare exact candidate IDs, resource assignments, order, and times for preference-ranked and earliest searches. Retain same-day urgent routing and referral when no candidate exists. Cover shared facilities, clinic hours, working-period gaps, inactive resources, confirmed patient overlaps and live patient holds.
- Cover live, expired, released, and out-of-window reservations, historical reserved rows, adjacent slots, and stored fractional timestamps. Include PostgreSQL coverage for the bulk queries and the existing contention, hold-expiry, and final-confirmation paths.
- Repeat the three measured cases with identical data, warmed runs, and one result. Verify that statements decrease and that extending the search range with the same catalog does not produce statement counts proportional to the number of candidate start times. Record elapsed times as observations and keep wall-clock thresholds out of automated tests.
- Run relevant Maven scheduling, availability, appointment API, and PostgreSQL regression tests. Record measured before and after results in `PROGRESS.md`.

Await approval before implementing the query changes and regression tests.
