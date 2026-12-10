# Patient Portal React Frontend

**Status** — Proposed. Implementation approval is pending.

## Objective

Build one React application with patient, office staff, and administrator portals. Use Vite, TypeScript, React Router, Axios, the Context API, and Bootstrap. Connect the frontend to the existing Spring Boot APIs. Keep the current mock triage engine for this frontend increment and defer trained ML integration. [SPECIFICATION.md](SPECIFICATION.md#13-api-and-frontend-requirements) · [PROGRESS.md](PROGRESS.md)

## Verified backend baseline

- `POST /api/auth/login` accepts email and password and returns `accessToken`, `tokenType`, and `expiresIn`. `GET /api/auth/me` returns the current account, holder, and roles. Access tokens last 15 minutes. The backend has no refresh or logout endpoint.
- Patient APIs cover appointment drafts, submission, proposal responses, booking changes, upcoming appointments, history, profile, insurance, bills, lab reports, and notifications. Appointment request validation can return HTTP 200 with `INVALID` and `validationErrors`. Booking and attendance mutations accept the original `updatedAt` value as `expectedUpdatedAt`.
- `OFFICE_STAFF` and `ADMIN` can use staff appointment routes. Insurance verification requires `OFFICE_STAFF`. Only `ADMIN` can use reminder settings. There are no public clinician, facility, or available-slot discovery endpoints.
- The repository has no existing frontend scaffold. The backend has no configured CORS policy for a separate frontend origin.

## Frontend structure and authentication

- Add a standalone `frontend/` Vite project. Use a single Bootstrap stylesheet, shared layout and feedback components, and pages grouped by feature. Keep form and page state local. Use Context for authentication and session state.
- Use React Router with a public sign-in route and protected patient, staff, and admin sections. Build navigation from the roles returned by `GET /api/auth/me`. Admins land on the reminder settings portal and can also open staff appointment monitoring. Expose insurance review only to accounts with `OFFICE_STAFF`. The server remains the authority for permissions and ownership.
- Use one Axios client with relative `/api` URLs and the `Authorization: Bearer` header for authenticated requests. Use the Vite development proxy for `/api`. For deployment, assume a same-origin reverse proxy or static host with `/api` forwarded to Spring Boot and SPA route fallback. A separate-origin deployment requires an explicit CORS decision.
- Keep the access token and current user in memory. Refreshing or closing the tab requires sign-in again. Clear the session on logout, at token expiry, or on an authenticated HTTP 401. Show a permission error for 403 without clearing the session. Keep tokens and credentials out of browser storage, logs, and frontend configuration.
- Provide accessible Bootstrap forms, clear loading and empty states, and error feedback for 400, 403, 404, 409, network failures, and validation results. Prevent repeated submissions while a write is pending. Reload server state after conflicts and leave retries explicit. Display clinic-local appointment times without shifting them to browser UTC. Preserve the original timestamp strings for concurrency requests.

## Functional milestones

### 1. App shell and sign-in

- Set up the Vite React TypeScript project, Bootstrap, Axios, routing, shared layout, navigation, and session context.
- Connect `POST /api/auth/login` and `GET /api/auth/me`. Route patients, office staff, and administrators to their respective landing pages. Add an unauthorized page and a route for unknown URLs.
- Verify valid and invalid sign-in, direct navigation to protected routes, local logout, exact server expiry handling, and role-specific navigation.

### 2. Patient appointment requests and proposals

- Use `GET/POST /api/patient/appointments` for the request list and draft creation. Use `GET/PUT /api/patient/appointments/{id}` for detail and complete draft replacement. Connect `POST /{id}/submit` and `POST /{id}/reopen` for submission and correction.
- Support all five visit types. Let the patient save incomplete drafts. Use the current intake, clinical context, preference, and consent DTOs. Show ML consent only for `CONSULTATION` and `FOLLOW_UP`, preserve unanswered consent and optional clinical data, and show backend validation errors by field. Scheduling rules, resources, and proposal generation stay on the server.
- Show active proposals and use `POST /{id}/proposal/accept`, `POST /{id}/proposal/reject`, and `POST /{id}/proposal/alternative` where the current state allows them. Use the current revision for each action. Show the saved patient-facing workflow state and booking details while keeping triage scores, bands, and audit data out of patient screens.
- Keep facility and clinician preferences optional. Use the returned proposal details and avoid requiring a resource picker or a client-side slot calendar.

### 3. Patient booking lifecycle

- Show `GET /api/patient/appointments/upcoming` and `GET /api/patient/appointments/history`, including retained booking details, cancellation reasons, and replacement links where returned.
- Connect `POST /api/patient/appointments/{id}/cancel` with a reason and the last known revision. For `POST /{id}/reschedule`, select an existing same-type replacement proposal and pass both appointment revisions. Keep this action distinct from regular acceptance. The server enforces timing, availability, and the non-overlap rule. On failure, refresh both records and show their saved states.
- Verify the patient can see the original and replacement in the expected lists. Exercise expired or conflicting proposals, stale revisions, and failed rescheduling.

### 4. Patient profile, records, and notifications

- View `GET /api/patient/profile` and edit supported contact fields with `PUT /api/patient/profile`. Send phone, address, and emergency contact in the same request. Collect complete nested data before submitting. Show established identity fields as read-only.
- Connect `GET/POST /api/patient/insurance` and `GET /api/patient/insurance/{id}` for insurance submissions, status, and rejection reason. A correction creates a new submission.
- Use the list and detail GET routes under `/api/patient/bills` and `/api/patient/lab-reports`. Keep both read-only and show lab result text as plain text on the detail page.
- Show the paginated feed from `GET /api/patient/notifications`. Link to the relevant owned appointment or insurance item where the API returns a source ID. Fetch when entering the feed and allow manual refresh.

### 5. Office staff operations

- Use `GET /api/staff/appointments/dashboard` for status counts and `GET /api/staff/appointments` for paginated results. Send the existing identifier query, status, visit type, page, and size. Use `GET /{id}` for details and `GET /{id}/triage` for saved staff-only assessment information.
- Connect `POST /{id}/triage/retry`, `POST /{id}/complete`, and `POST /{id}/no-show` with the current revision. Expose actions for the applicable state and render the actual server outcome, including pending triage and conflict responses.
- Connect the pending queue and detail routes under `/api/staff/insurance`. After staff verify with the insurer outside the portal, use `POST /{id}/decision` to record `VERIFIED` or `REJECTED`. Require the patient-facing reason for rejection. Reload the queue and detail after decisions or conflicts.

### 6. Administrator reminder settings

- Use `GET/PUT /api/admin/reminder-settings` for the shared `daysBefore` setting. Show the unset state, validate integers from 1 to 90, and confirm the saved value. Keep the administrator section focused on the settings endpoint and existing authorized staff monitoring.

## Verification and scope

- [ ] Build and type-check the frontend. Verify the Vite proxy against the existing Spring Boot API using synthetic data and dev-profile accounts.
- [ ] Test authentication and request handling for login, logout, expiry, 401, 403, and role-specific navigation. Verify patients cannot access staff views and admin-only users cannot review insurance.
- [ ] Run browser smoke tests for the milestones with at least two synthetic patients, an office staff user, and an administrator. Cover conditional consent, booking conflicts, ordinary acceptance versus rescheduling, read-only records, notification ownership, retry, attendance, insurance review, and reminder settings.
- [ ] Verify the interface is usable with keyboard navigation and at mobile and desktop sizes. Confirm drafts, server errors, and sensitive fields display only in their intended roles.
- [ ] Record completed milestones, test results, and any API gaps in PROGRESS.md after verification.

The MVP uses the existing backend and mock triage. Trained ML, clinical handoff coordination, new resource discovery or administration APIs, profile approval, email, messaging, refills, payments, and record authoring remain deferred. Wait for approval before creating frontend source or changing the backend. [AGENTS.md](AGENTS.md)
