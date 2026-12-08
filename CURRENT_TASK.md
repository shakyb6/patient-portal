# Migrate API Authentication to JWT Access Tokens

**Status** — Implemented and verified on 2026-12-08.

## Objective

Replace the portal API's session authentication with Spring Security bearer authentication using access tokens signed with HS256 and valid for 15 minutes. Keep the existing identity and authorization behavior. The previous appointment validation task is recorded in [PROGRESS.md](PROGRESS.md).

This task implements the JWT authentication requirements in [SPECIFICATION.md](SPECIFICATION.md), including AUTH-04 through AUTH-06, and follows the security rules in [AGENTS.md](AGENTS.md).

## Requirements

- Keep `POST /api/auth/login` and its existing email, BCrypt password, account status, and holder eligibility checks. On success, return HTTP 200 with `accessToken`, `tokenType` set to `Bearer`, and `expiresIn` set to `900` seconds. Invalid credentials or ineligible accounts receive HTTP 401.
- Accept tokens only in the `Authorization: Bearer` header. Use Spring Security's built-in OAuth2 Resource Server support for bearer authentication. Require the HS256 signature, expected issuer and audience, account ID as the subject, and both `iat` and `exp`. Reject future issuance, nonpositive lifetimes, and lifetimes longer than 900 seconds. Set expiry to 900 seconds for login-issued tokens.
- Resolve the verified subject through the existing account repository on protected requests. Recheck account status and holder eligibility. Construct the existing `AuthenticatedUser` with the current holder and roles from the server-side record.
- Keep `GET /api/auth/me`, the existing patient, staff, and admin route permissions, and the service-level ownership checks. Return HTTP 401 for missing or invalid authentication and HTTP 403 when authenticated users lack the required route role. Preserve existing ownership-related responses.
- Retire `GET /api/auth/csrf` and `POST /api/auth/logout` as part of the migration. Client logout discards the token. A copy remains usable until expiration while the account stays eligible. Users sign in again for a new token.

## Security and scope constraints

- Load the signing key from external configuration. Require at least 32 random bytes and fail startup if the key is missing, malformed, or too short. Keep keys and tokens out of source control and logs. Use HTTPS in deployment.
- Keep tokens free of passwords, password hashes, contact details, and clinical data. Use current server-side roles for authorization.
- Use a stateless API security chain. Do not create an authentication session or accept credentials from cookies or URL parameters. Limit the CSRF configuration change to the header-only API and keep protection for any cookie-authenticated endpoints.
- Use the existing account and patient/staff records. No refresh tokens, new database tables, token store, revocation list, or custom JWT filters.
- Keep JWT and Spring Security code outside domain models. Reuse existing account verification and retain `AuthenticatedUser`. Scope the changes to authentication wiring, login response, configuration, and focused tests. Use synthetic data.
- Run demo data initializers only when Spring lists `dev` as an active profile. A fallback default profile must not trigger seeding.

## Acceptance criteria

- [x] An eligible login returns a usable HS256 access token with a 900-second expiry. Wrong credentials, inactive accounts, and ineligible holders receive HTTP 401.
- [x] A valid bearer token reaches `GET /api/auth/me` and permitted patient routes with an `AuthenticatedUser` principal. Missing, malformed, incorrectly signed, or wrong-algorithm tokens receive HTTP 401. Wrong issuer, wrong audience, and missing required claims also produce HTTP 401. A token works immediately before its expiration and is rejected at the exact expiration instant and afterward.
- [x] Missing `iat` or `exp`, future issuance, and zero or negative lifetimes return HTTP 401. A 900-second token is accepted before expiry, and a 901-second token is rejected.
- [x] An account locked, disabled, or removed after token issuance loses access on the next request. A role change takes effect on the next request, and an ineligible holder is denied.
- [x] Existing route rules and patient ownership checks still apply. A valid account without the route role receives HTTP 403. Supplying another patient's ID does not change which profile is read or updated.
- [x] Login and authenticated requests create no authentication session or cookies. Tokens in cookies or query parameters and existing session authentication are ignored. Header-authenticated API writes work without a CSRF token. The legacy CSRF and logout routes are retired.
- [x] Startup rejects a missing, malformed, or undersized signing key. The migration adds no refresh endpoint, database tables, or custom JWT filters.
- [x] Mocked demo initializers run with active `dev` and receive no calls with the default profile, `prod`, or fallback-only `dev`.
- [x] Focused authentication tests and the existing PostgreSQL suite passed with `APPOINTMENT_TEST_JDBC_URL` set. Verified results are recorded in [PROGRESS.md](PROGRESS.md).

## Configuration and verification

Set `PORTAL_JWT_SECRET` externally to the Base64 encoding of at least 32 randomly generated bytes. Each protected request reloads the account and checks holder eligibility. Logout is local to the client. A copied token remains usable until its expiry while account and holder eligibility continue to pass.

`mvn test` passed 35 cases with zero failures, errors, or skips. The 14 JWT cases used Spring MVC and Spring Security with mocked account and holder repositories. The 4 profile cases exercised the runner with mocked initializers and wrote no demo records. The 17 appointment cases ran against disposable PostgreSQL 18.6. [JWT acceptance tests](src/test/java/com/patientportal/infrastructure/security/JwtAuthenticationAcceptanceTest.java) · [Demo profile tests](src/test/java/com/patientportal/DemoProfileInitializationTest.java)

## Deferred production security improvements

Deployment verification remains open for HTTPS, signing-key management, log redaction, and an end-to-end PostgreSQL-backed login. Keep `dev` disabled in production and replace base Hibernate auto-update with controlled migrations. [Production security requirements](SPECIFICATION.md#deferred-production-security-improvements)
