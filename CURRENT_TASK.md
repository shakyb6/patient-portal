# Temporary Resource Reservations for Appointment Proposals

**Status** — Approved and implemented. Verification results are recorded in [PROGRESS.md](PROGRESS.md).

## Objective

Give a newly offered appointment a temporary resource hold that defaults to 30 minutes. Extend the existing `ResourceReservation` aggregate and preserve atomic confirmation, cancellation, and rescheduling. [Pre-change locking workflow](APPOINTMENT_LOCKING_WORKFLOW.md) · [SPECIFICATION.md](SPECIFICATION.md#9-scheduling-proposals-and-reservations-sch)

## Pre-change behavior

- `AutomaticAppointmentProposalService` saves an offer in `AWAITING_PATIENT_RESPONSE`. `AppointmentBookingService` creates the reservation only when accepting the proposal.
- `ResourceReservation` currently has `RESERVED` and `RELEASED` states. The availability query checks unreleased allocations by resource type and ID. Its PostgreSQL entity uses `@Version`.
- `PostgresBookingLocks` acquires transaction-scoped advisory locks for the patient and allocated doctors, nurses, and rooms. Facilities are shared. Staff triage retry already takes the patient lock before it can generate a proposal, which matters when proposal generation starts taking resource locks.
- `AppointmentLifecycleService` verifies the linked confirmed reservation before cancellation, rescheduling, or attendance. The existing reminder job targets confirmed bookings. Proposal start-time expiry is checked during acceptance.

## Implemented behavior

1. **Hold and deadline.** Add a temporary state to `ResourceReservation`. Store its deadline and retain guarded transitions to confirmed `RESERVED`, `RELEASED`, or `EXPIRED`. Use the existing reservation ID and allocation when a hold is confirmed. Read a positive Spring duration setting such as `portal.appointments.hold-duration`, with a default of `PT30M`. Persist the deadline at creation. The deadline is the earlier of the configured duration and the slot start. At the exact deadline, the hold is expired. A configuration change applies to new holds.
2. **Offer creation.** When the system selects a proposal, lock the patient and assigned exclusive resources, recheck current state, slot time, schedules, reservations, and patient overlap, and write the proposal and its matching hold in one transaction. Use the same path for planned services, successful triage, staff retry, and alternatives. Limit each request to one active hold. An eligible overlapping hold blocks competing resources and competing holds for the same patient. Keep facilities shared and keep existing visit type, duration, and allocation rules.
3. **Accept and reject.** Acceptance verifies the saved revision and the hold's appointment, slot, allocation, and deadline under the same locks. Check current availability while excluding only that specific hold. Promote it in place and save the confirmed appointment and existing confirmation alert in one transaction. Rejecting an offer releases its live hold in the same transaction. Preserve the existing ordinary booking-conflict reset and return 409 for an expired or conflicting offer. Keep rejection and alternative-search rules for explicitly declined slots.
4. **Cancel and reschedule.** Leave the existing cutoff, reservation release, and alert behavior for confirmed bookings in place. Rescheduling still uses an existing same-type replacement proposal with a non-overlapping slot. Lock both allocations and promote the matching replacement hold, release the original reservation, and record the swap and alert together. An expired or conflicting replacement returns 409 and preserves the original booking and reservation. Confirmed bookings remain reserved according to their booked interval.
5. **Expiry and a fresh proposal.** Make availability ignore a temporary hold as soon as the server clock reaches its deadline, even if cleanup has yet to run. Add a small scheduled cleanup that processes expired holds in bounded batches, takes the same locks, and rechecks the expiry and appointment link. Persist the expired state and clear the matching pending proposal to `AWAITING_PROPOSAL`. An authorized patient can use the existing alternative action to replace an expired offer before cleanup catches up. Handle a stale expiry or cleanup request by reloading the current revision and letting the patient retry explicitly.

## Locking and PostgreSQL compatibility

- Keep PostgreSQL transaction-scoped advisory locks, JPA `@Version`, and exact client revision checks. Keep rechecks in the transaction that owns the locks. Adopt one lock hierarchy across all callers, with the patient key first and all required exclusive resource keys deduplicated and sorted afterward. Rescheduling takes the union of both allocations in one pass. This covers proposal creation from a staff retry that already holds the patient key.
- The controller starts the retry scope before calling the transactional submission, alternative, or staff retry service. Each of up to three attempts runs in its own service transaction. An internal contention signal rolls back all staged writes and releases advisory locks before the next search. The retry scope retains only the engine outcome for the current input. The successful attempt saves the assessment, appointment, and hold together. If a caller already owns a transaction, it makes a single attempt. Each transaction acquires at most one candidate's exclusive resource set. An exhausted race leaves the request ready for scheduling. A fresh urgent same-day search that finds no slot still refers to clinical staff.
- Accept, reject, and reschedule save any expiry and request reset under the booking locks. They return an empty result to the controller, which maps it to HTTP 409 after the service transaction commits. Cleanup commits each candidate in its own transaction.
- Use additive nullable hold fields on the existing reservation mapping and an optional hold link on the appointment. Keep old reservation IDs, allocations, releases, and timestamps. Restore old rows with existing confirmed or released semantics. Preserve the on-accept reservation path for pre-upgrade offers without a hold, while those requests still check active holds. Require the linked hold for new offers. Verify an upgrade using pre-change fixtures. Enable hold creation after all booking writers have the new queries and lock order.
- Use one server-side clock for deadline checks. Persist the deadline with unambiguous time zone semantics and compare it consistently in read queries and transactions. Use the existing resource and slot mappings for the allocation. Keep alerts and reminders tied to the confirmed booking and its existing lifecycle.

## Patient frontend

- Add an optional server-provided expiry timestamp to the existing proposal and summary DTOs. Display the deadline in proposal details and reschedule comparisons. Disable acceptance when the displayed deadline passes and offer an explicit action to refresh or request a fresh proposal. Keep the server authoritative for expiry and revision conflicts.
- Use the existing proposal routes and Axios client. Handle 409 by refreshing the saved request, and refresh both bookings after a reschedule conflict. Preserve draft fields, preferences, and existing booked appointment displays. Older proposals without a deadline can use the existing presentation until handled by the server.

## Acceptance criteria

- [x] Verify hold creation, promotion using the same ID, rejection release, equality at the deadline, the slot-start cap, expiry, and default or overridden duration. Verify legacy confirmed, released, and pending-proposal fixtures. Verify both legacy confirmation and an active hold across application restarts against the same PostgreSQL data.
- [x] Verify that a live hold blocks competing patients before cleanup and stops blocking at expiry. Existing tests verify adjacent slots and shared facility behavior.
- [x] Race competing hold creation and acceptance against expiry and rejection. Verify one engine call and assessment per submitted request, idempotent expiry cleanup, and atomic rollback of an acceptance and its alert.
- [x] Verify ordinary booking success and conflicts, reject and alternative actions, cancellation cutoffs, rescheduling, and urgency routing. Verify that an expired replacement leaves the original booking intact.
- [x] Verify ownership, JWT roles, and stale revisions with API tests. Verify expiry display, fresh proposals, acceptance, and reschedule expiry in Edge. Run frontend lint, build, and the full Maven suite.

- [x] Race rescheduling using a held replacement against cancellation and expiry cleanup. Race same-patient submissions with disjoint exclusive resources and verify that adjacent offers remain eligible.
- [x] Upgrade a disposable PostgreSQL database created by `fe1abe6`. Verify the four new nullable columns, exact preservation of legacy appointment, reservation, and allocation data, and successful booking of both a legacy proposal and a new held proposal.

## Scope

Set `PORTAL_APPOINTMENT_HOLD_DURATION` to an ISO-8601 duration to override `PT30M`. During a staged rollout, set `PORTAL_APPOINTMENT_HOLDS_ENABLED=false` until all booking writers use the updated queries and lock order. This switch controls creation only. Existing holds continue to expire normally. Administrator settings UI and new aggregates are deferred. [AGENTS.md](AGENTS.md)
