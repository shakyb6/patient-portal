# Frontend milestone 6 — Administrator dashboard and reminder settings

**Status** — Implemented and verified on 2026-12-11.

## Objective

Replace the administrator landing placeholder at `/admin` with a responsive dashboard for the shared patient reminder setting. Give administrators a direct link to the existing staff appointment dashboard at `/staff`. Reuse staff sign-in, the portal layout, the Axios client, and Bootstrap cards, forms, and feedback components. [Specification §12–§13](SPECIFICATION.md) · [Verified backend and frontend baseline](PROGRESS.md)

## Administrator dashboard

- **Reminder settings.** Load the current configuration on entry. Show **Not configured** when the API returns null. Otherwise show the saved number of calendar days before a booking and prefill the edit field. Keep the saved value visible while the administrator edits.
- **Edit reminder lead time.** Use one numeric field with a visible label, instructions, and a **Save reminder settings** button. Accept whole numbers from **1 to 90** inclusive. Give readable feedback for an empty field, fractional value, or value outside that range. Send a numeric `daysBefore` after validation.
- **Save and recovery.** Disable repeat saves while a write is pending. Update the displayed configuration from the successful response and confirm the save. On a load failure, show Retry. After an uncertain write outcome, reload the current setting before offering another save.
- **Appointment monitoring.** Add a link to `/staff` for the existing dashboard, filters, and appointment details. Keep the current appointment roles and office-staff-only insurance access.
- **Access.** Use the existing `ADMIN` guard for the dashboard and settings form. Signed-out visits to `/admin` use staff sign-in and restore the route for authorized administrators. Reuse the current 401 session handling, and show access denied for insufficient permissions. The server remains the authority for role checks and validation.

## Existing API contract

| Endpoint | Request and result |
| --- | --- |
| `GET /api/admin/reminder-settings` | Returns `{ "daysBefore": null }` before setup or the saved integer. |
| `PUT /api/admin/reminder-settings` | Accepts `{ "daysBefore": 7 }` for example, and returns the saved value. The server rejects missing, fractional, and out-of-range values with HTTP 400. Both methods require an authenticated administrator. |

The setting applies to eligible confirmed bookings and is used by the existing hourly scheduler on its next run. Reuse the existing endpoints, reminder behavior, and staff monitoring screens.

## Acceptance criteria

- [x] With a synthetic administrator account, verify the unset state, a valid save, the updated display, and persistence on reload. Check the inclusive boundaries of 1 and 90 days.
- [x] Verify blank, fractional, and out-of-range values produce useful feedback and preserve the saved configuration. Verify repeat saves are blocked and load or uncertain save failures allow a safe retry.
- [x] Verify administrator sign-in and deep linking, access to staff appointment monitoring, and denial of settings access for office staff and patients. Confirm the administrator link does not grant insurance review.
- [x] Verify keyboard navigation and narrow and desktop layouts. Run frontend lint and build, the relevant Maven reminder settings and JWT tests, and browser checks with synthetic accounts. Update `PROGRESS.md` after verification.
