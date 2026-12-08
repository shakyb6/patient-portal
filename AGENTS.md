# Patient Portal — Development Instructions

## Technology Stack

- Java 21
- Spring Boot
- Maven
- PostgreSQL
- Spring Data JPA and Hibernate
- Spring Security
- React frontend (future implementation)

## Architecture

Follow layered architecture with Domain-Driven Design principles.

The project contains four primary layers:

- domain
- application
- infrastructure
- presentation

## Architecture Rules

- Keep domain models framework-independent.
- Do not add Spring or JPA annotations to domain models.
- Keep business rules inside domain models and domain services.
- Application services orchestrate use cases.
- Repository interfaces belong to the domain layer.
- Repository implementations belong to the infrastructure layer.
- Use separate JPA persistence entities and mappers.
- Controllers must delegate business operations to application services.
- Use DTOs for API requests and responses.
- Reference other aggregates through identifiers.
- Preserve existing aggregate boundaries.
- Follow SOLID principles without unnecessary abstraction.

## Security Rules

- Use stateless JWT access tokens for the portal API. Sign with HS256 and expire tokens 15 minutes after issuance. Accept tokens only in the Authorization bearer header.
- Configure the HS256 signing key externally. Require at least 32 random bytes. Fail startup if the key is missing or invalid, and keep keys and tokens out of source control and logs.
- Use Spring Security's built-in bearer authentication. Do not add refresh tokens, token storage, new database tables, or custom JWT filters.
- Reload and verify the current account and holder on protected requests. Preserve AuthenticatedUser, role-based access, and patient ownership checks. Keep JWT and Spring Security details outside the domain.
- Preserve CSRF protection for cookie-authenticated endpoints. Scope any CSRF exemption to the stateless, header-only API.
- Never store plaintext passwords.
- Use BCrypt password hashing.
- Do not implement public self-registration.
- Only established patients and authorized staff can receive portal accounts.
- Enforce role-based authorization and patient data ownership.
- Never expose password hashes in API responses.
- Keep demo credentials restricted to local development.
- Never access or use real patient data for development or testing.

## Appointment Rules

- Appointment is the aggregate root for the appointment request lifecycle.
- AppointmentProposal is a value object.
- TriageAssessment is a separate aggregate.
- ResourceReservation is a separate aggregate.
- Preserve existing appointment status transitions.
- Invalid appointment requests must not proceed to AI triage.
- AI triage must classify urgency, not diagnose or prescribe treatment.
- Prevent overlapping appointments and resource double booking.

## Development Workflow

- Read existing source code before implementing changes.
- Read SPECIFICATION.md, PROGRESS.md and ROADMAP.md when available.
- Verify documented progress against actual source code.
- Do not rewrite existing working implementations unnecessarily.
- Prefer simple, beginner-friendly solutions.
- Implement one feature at a time.
- Explain the proposed approach before modifying files.
- Wait for approval before implementation.
- Run relevant Maven tests after implementation.
- Explain all changes, assumptions and remaining limitations.
- Update PROGRESS.md after verifying completed features.
- Do not commit, push, delete database records or modify credentials without approval.
- Stop after completing the requested task.

## Spec-Driven Development Workflow

Before implementing any feature:

1. Read SPECIFICATION.md, PROGRESS.md and CURRENT_TASK.md.
2. Inspect the relevant existing source code.
3. Check the current task against project requirements.
4. Propose an implementation plan and wait for approval.
5. Implement only the approved task.
6. Run relevant tests and verify acceptance criteria.
7. Update PROGRESS.md after successful verification.

Do not modify project requirements or aggregate boundaries without approval. Report conflicting requirements, assumptions and limitations.
