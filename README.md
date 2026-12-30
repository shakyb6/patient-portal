# Patient Portal

A web portal for requesting clinic visits, managing confirmed appointments, and accessing patient records. It gives patients a single place to follow their requests and gives clinic staff tools to monitor triage, scheduling, attendance, and insurance.

## Implemented features

| Portal | Features |
| --- | --- |
| Patient | Dashboard, appointment drafts and submissions, proposal responses, upcoming appointments and history, cancellation and rescheduling, profile and contact updates, insurance submissions and status, read-only bills and lab reports, notifications, and FHIR downloads. |
| Office staff | Appointment monitoring with search and filters, triage details and retry, completion and no-show recording, and insurance verification. |
| Administrator | Appointment monitoring and configurable appointment reminders. |

## Stack and structure

The backend uses Java 21, Spring Boot 4.1, Spring Security, Spring Data JPA, Hibernate, PostgreSQL, Maven, and HAPI FHIR R4. The frontend uses React, TypeScript, Bootstrap, Axios, and Vite. The optional triage service uses Python, FastAPI, and a saved scikit-learn Random Forest model.

| Path | Responsibility |
| --- | --- |
| `src/main/java/com/patientportal/domain/` | Appointment and other domain models, business rules, and repository interfaces. |
| `src/main/java/com/patientportal/application/` | Use cases for scheduling, triage, patient records, and notifications. |
| `src/main/java/com/patientportal/infrastructure/` | PostgreSQL adapters, JPA entities, JWT implementation, scheduled jobs, and FastAPI client. |
| `src/main/java/com/patientportal/presentation/` | REST controllers, response models, FHIR mapping, and API security rules. |
| `frontend/`, `ai-triage/`, `src/test/` | Portal UI and browser tests, demo prediction service and model artifacts, and backend tests. |

## Authentication and authorization

Separate patient and staff login pages use the same backend login API. The backend verifies BCrypt password hashes and issues stateless, 15-minute HS256 bearer tokens. React keeps the token in tab-scoped session storage and restores the session through `GET /api/auth/me`. Spring Security verifies incoming tokens and resolves the current account and holder. Role checks protect patient, staff, and admin routes, and ownership checks scope patients to their own records.

## Appointments, triage, and FHIR

Patients save a draft, submit it for validation, and respond to a slot proposal when one is available. Eligible clinical requests with consent go through urgency triage. Planned services such as lab visits can bypass scoring. The mock scorer is the default. The optional FastAPI service uses a model trained on synthetic data and is for local demonstrations only. Enable `PORTAL_DEMO_EMERGENCY_OVERRIDE=true` to demonstrate emergency screening and referral independently of consent and model availability.

Scheduling uses clinic hours, resource schedules, existing bookings, urgency, and patient preferences to rank candidate slots. A proposal can temporarily hold resources. Booking uses PostgreSQL transaction-scoped advisory locks for the patient and resources, stale-update checks, and a final availability check before confirmation. Scheduled jobs expire holds and create in-portal reminders.

Patients can download FHIR R4 JSON from **Profile** and **My appointments**. The authenticated, read-only API serves a `Patient` at `GET /api/patient/fhir/profile`, a collection `Bundle` at `GET /api/patient/fhir/appointments`, and one `Appointment` at `GET /api/patient/fhir/appointments/{id}`. Exports include only the caller's own data and only bookings that are still confirmed. Booking times use the clinic clock, which currently follows the backend JVM timezone.

## Run locally

Install **JDK 21**, **Maven**, **PostgreSQL**, and **Node.js 22.12+** with npm. Install **Python 3.12** if you plan to run FastAPI. The examples use PowerShell and disposable local data.

1. Start PostgreSQL and create a database named `patient_portal`. The backend defaults to `localhost:5432` and the `postgres` role. Set `SPRING_DATASOURCE_URL` and `SPRING_DATASOURCE_USERNAME` if your local setup differs. Hibernate creates or updates the tables on startup. See [application.properties](src/main/resources/application.properties).
2. From the project root, supply the database password and a local JWT signing key, then start Spring Boot on port 8080. The explicit `dev` profile seeds local demo accounts and clinic data. Keep passwords and signing keys out of source control.

   ```powershell
   $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'PostgreSQL password' -AsSecureString)).Password
   $key = New-Object byte[] 32
   $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
   $rng.GetBytes($key)
   $rng.Dispose()
   $env:PORTAL_JWT_SECRET = [Convert]::ToBase64String($key)
   $env:SPRING_PROFILES_ACTIVE = 'dev'
   mvn spring-boot:run
   ```

3. In another terminal at the project root, start the frontend. Open the URL printed by Vite, normally `http://localhost:5173`. Vite proxies `/api` requests to the backend.

   ```powershell
   cd frontend
   npm ci
   npm run dev
   ```

For the optional local FastAPI service, follow the [triage API setup](ai-triage/api/README.md). Start it before Spring Boot, then set `PORTAL_TRIAGE_ENGINE=fastapi` in the backend terminal and keep the explicit `dev` profile. The default FastAPI URL is `http://127.0.0.1:8000`.

## Testing

- **Backend.** Run `mvn test` from the project root. To include PostgreSQL integration tests, set `APPOINTMENT_TEST_JDBC_URL`, `APPOINTMENT_TEST_DB_USER`, and `APPOINTMENT_TEST_DB_PASSWORD` for a disposable database. The database user needs permission to create test schemas. FHIR resource and ownership checks are in `PatientAppointmentApiTest`.
- **Frontend.** From `frontend/`, run `npm run lint`, `npm run build`, `npm run test:auth`, and `npm run test:portals`. The browser tests use Chromium-based browsers with synthetic API fixtures. Set `CHROME_BIN` to the browser executable if it is not detected.
- **FastAPI.** From `ai-triage/`, run `python -m unittest discover -s api -v` with the virtual environment from the [triage API setup](ai-triage/api/README.md).
