# Separate patient and staff sign-in

**Status** — Implemented and verified on 2026-12-10.

## Objective

Provide distinct patient and staff login pages using the existing Bootstrap layout, shared `SignIn` form, Axios client, and authentication Context. The Spring Boot API remains the authority for account eligibility, roles, and patient ownership. [Specification §5 and §13](SPECIFICATION.md) · [Verified frontend baseline](PROGRESS.md)

## Routes and roles

| Login page | Accepted roles from `GET /api/auth/me` | Default destination |
| --- | --- | --- |
| `/login/patient` | `PATIENT` | `/patient` |
| `/login/staff` | `OFFICE_STAFF` or `ADMIN` | `/admin` for administrators, `/staff` for office staff |

Keep `/login` as a shortcut to patient sign-in and keep it as the signed-out entry point from `/`. Give each login page a distinct heading and a link to the other page. Redirect signed-out visits to `/patient` to patient sign-in and visits to `/staff` or `/admin` to staff sign-in. After login, restore the requested route only if it belongs to that portal and the account has access. Otherwise use the default destination.

## Proposed implementation

1. Parameterize the existing login route and `SignIn` form with the portal being used. Keep the current fields, validation, pending state, and credential and network error handling.
2. Use the same `POST /api/auth/login` request to obtain a JWT, then send it to `GET /api/auth/me` in the bearer header. Check the returned roles against the selected login page before storing the user or activating the token in Context. On mismatch, discard the candidate token and keep the user signed out on the current page. Show a message directing them to the other sign-in page. A pending attempt from a page the user has left must never activate a session.
3. Preserve the existing role guards, token expiry, 401 and 403 handling, and local sign-out. Return users to the relevant login page when their session ends. Keep tokens and credentials out of browser storage, URLs, and logs. Use the existing Vite proxy and backend endpoints as implemented.

## Acceptance criteria

- [x] Each login page identifies its audience and links to the other. The root and legacy `/login` lead signed-out users to patient sign-in.
- [x] Synthetic patient, office staff, and administrator accounts can sign in on their allowed pages and reach the expected destinations. Signed-out deep links lead to the appropriate login page. Sign-in restores permitted destinations and falls back to the account's default when the requested route requires a different role.
- [x] A patient is rejected on the staff page, and office staff and administrators are rejected on the patient page. Each mismatch shows clear feedback, leaves the user signed out, and keeps the candidate token out of Context, browser storage, and subsequent API requests. The user can retry or switch pages. Switching during a pending login cannot activate the abandoned attempt.
- [x] Verify invalid credentials, expiry, sign-out, authenticated 401, and 403. After a reload, a protected page still requires sign-in. Wrong-role protected routes still show access denied.
- [x] Run frontend lint and build, the targeted Maven JWT acceptance suite, and browser checks against the existing API using synthetic dev accounts. Record verified results in `PROGRESS.md` after implementation.

Backend changes, feature screens, and trained ML integration are outside this increment.
