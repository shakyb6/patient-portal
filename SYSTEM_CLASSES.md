# Patient Portal class and component reference

This inventory covers all 221 top-level Java production types, including classes, records, enums, and interfaces. It also lists 50 named nested production types, the 35 TypeScript and React source modules, the FastAPI types, and the 28 top-level Java test and support types. Test-local fixtures are covered by their enclosing test classes.

Start with [how an appointment moves through the layers](APPOINTMENT_WORKFLOW.md) if you want to see the classes working together.

## How the layers communicate

- React sends HTTP requests through the shared Axios client. Controllers check request shape and delegate to application services.
- Application services run a use case, coordinate transactions, and call domain types and repository interfaces.
- The domain owns business rules and state. Infrastructure implements persistence, authentication, scheduled jobs, and FastAPI connectivity.
- Controllers return response objects for React to render.

## Bootstrap and shared configuration

| Type or module | Responsibility |
| --- | --- |
| [`PatientPortalApplication`](src/main/java/com/patientportal/PatientPortalApplication.java) | Starts Spring Boot and runs synthetic initialization when the dev profile is explicitly active. |
| [`DomainServiceConfig`](src/main/java/com/patientportal/config/DomainServiceConfig.java) | Wires the clinic clock, scheduling policies, appointment validation, and availability into Spring. |
| [`NotificationSchedulingConfig`](src/main/java/com/patientportal/config/NotificationSchedulingConfig.java) | Enables Spring scheduled background jobs. |

## Presentation

### Controller

| Type or module | Responsibility |
| --- | --- |
| [`AdminReminderSettingsController`](src/main/java/com/patientportal/presentation/controller/AdminReminderSettingsController.java) | Exposes the admin-only reminder setting read and update API. |
| [`AuthController`](src/main/java/com/patientportal/presentation/controller/AuthController.java) | Handles credential login, access-token issuance, and the authenticated user endpoint. |
| [`PatientAppointmentController`](src/main/java/com/patientportal/presentation/controller/PatientAppointmentController.java) | Exposes draft CRUD, submission, guidance receipt, proposal responses, booking actions, and history. |
| [`PatientInsuranceController`](src/main/java/com/patientportal/presentation/controller/PatientInsuranceController.java) | Exposes a patient's insurance submission and owned policies. |
| [`PatientNotificationController`](src/main/java/com/patientportal/presentation/controller/PatientNotificationController.java) | Returns the authenticated patient's paginated notifications. |
| [`PatientProfileController`](src/main/java/com/patientportal/presentation/controller/PatientProfileController.java) | Returns and updates the authenticated patient's profile. |
| [`PatientRecordsController`](src/main/java/com/patientportal/presentation/controller/PatientRecordsController.java) | Exposes read-only patient-owned bills and lab reports. |
| [`PatientResourceCatalogController`](src/main/java/com/patientportal/presentation/controller/PatientResourceCatalogController.java) | Returns active doctor and facility options for appointment forms. |
| [`StaffAppointmentController`](src/main/java/com/patientportal/presentation/controller/StaffAppointmentController.java) | Exposes staff dashboard, search, details, triage review and retry, and attendance. |
| [`StaffInsuranceController`](src/main/java/com/patientportal/presentation/controller/StaffInsuranceController.java) | Exposes the staff insurance review queue, policy details, and decisions. |

### DTOs

| Type or module | Responsibility |
| --- | --- |
| [`AppointmentDraftFields`](src/main/java/com/patientportal/presentation/dto/AppointmentDraftFields.java) | Maps the draft HTTP payload to application and domain values and maps saved drafts back to the API shape. |
| [`CancelAppointmentRequest`](src/main/java/com/patientportal/presentation/dto/CancelAppointmentRequest.java) | Carries the cancellation reason and expected appointment revision. |
| [`ProposalAction`](src/main/java/com/patientportal/presentation/dto/ProposalAction.java) | Carries the expected appointment revision for guarded actions. |
| [`RescheduleAppointmentRequest`](src/main/java/com/patientportal/presentation/dto/RescheduleAppointmentRequest.java) | Carries replacement ID and revisions for both appointments. |
| [`AddressRequest`](src/main/java/com/patientportal/presentation/dto/request/AddressRequest.java) | Carries address input for a patient profile update. |
| [`EmergencyContactRequest`](src/main/java/com/patientportal/presentation/dto/request/EmergencyContactRequest.java) | Carries emergency-contact input for a profile update. |
| [`InsuranceDecisionRequest`](src/main/java/com/patientportal/presentation/dto/request/InsuranceDecisionRequest.java) | Carries the staff decision and any rejection reason. |
| [`InsuranceSubmissionRequest`](src/main/java/com/patientportal/presentation/dto/request/InsuranceSubmissionRequest.java) | Carries insurer and membership details submitted by the patient. |
| [`LoginRequest`](src/main/java/com/patientportal/presentation/dto/request/LoginRequest.java) | Carries the email and password for the login endpoint. |
| [`PatientProfileUpdateRequest`](src/main/java/com/patientportal/presentation/dto/request/PatientProfileUpdateRequest.java) | Carries the editable patient contact details and nested input. |
| [`AccessTokenResponse`](src/main/java/com/patientportal/presentation/dto/response/AccessTokenResponse.java) | Returns the access token, bearer type, and lifetime. |
| [`AddressResponse`](src/main/java/com/patientportal/presentation/dto/response/AddressResponse.java) | Returns patient address details. |
| [`ApiErrorResponse`](src/main/java/com/patientportal/presentation/dto/response/ApiErrorResponse.java) | Defines the shared HTTP error payload. |
| [`AppointmentResponse`](src/main/java/com/patientportal/presentation/dto/response/AppointmentResponse.java) | Returns detailed patient appointment state, errors, applicable proposal, guidance, and booking information. |
| [`AppointmentSummaryResponse`](src/main/java/com/patientportal/presentation/dto/response/AppointmentSummaryResponse.java) | Returns compact appointment data for list screens, with staff identity fields where applicable. |
| [`BillResponse`](src/main/java/com/patientportal/presentation/dto/response/BillResponse.java) | Returns bill data for the patient UI. |
| [`EmergencyContactResponse`](src/main/java/com/patientportal/presentation/dto/response/EmergencyContactResponse.java) | Returns emergency-contact information for the patient profile. |
| [`InsuranceResponse`](src/main/java/com/patientportal/presentation/dto/response/InsuranceResponse.java) | Returns insurance status and defines staff detail and review-queue payloads. |
| [`LabReportResponse`](src/main/java/com/patientportal/presentation/dto/response/LabReportResponse.java) | Returns lab-report detail and defines a lightweight list summary. |
| [`LoginResponse`](src/main/java/com/patientportal/presentation/dto/response/LoginResponse.java) | Returns the current account, holder, and roles from the authenticated user endpoint. |
| [`NotificationResponse`](src/main/java/com/patientportal/presentation/dto/response/NotificationResponse.java) | Returns notification data and defines the paginated feed response. |
| [`PatientAppointmentResponses`](src/main/java/com/patientportal/presentation/dto/response/PatientAppointmentResponses.java) | Builds appointment responses and resolves display names for assigned resources. |
| [`PatientProfileResponse`](src/main/java/com/patientportal/presentation/dto/response/PatientProfileResponse.java) | Returns the patient profile and contact information. |
| [`StaffAppointmentResponse`](src/main/java/com/patientportal/presentation/dto/response/StaffAppointmentResponse.java) | Defines staff appointment details, counts, pages, retry results, and assessment and safety audit payloads. |

### Exception

| Type or module | Responsibility |
| --- | --- |
| [`AppointmentExceptionHandler`](src/main/java/com/patientportal/presentation/exception/AppointmentExceptionHandler.java) | Maps appointment errors and stale writes to HTTP responses. |
| [`GlobalExceptionHandler`](src/main/java/com/patientportal/presentation/exception/GlobalExceptionHandler.java) | Maps shared application errors to the common API error shape. |
| [`NotificationExceptionHandler`](src/main/java/com/patientportal/presentation/exception/NotificationExceptionHandler.java) | Translates notification endpoint validation and access errors into HTTP responses. |
| [`RecordsExceptionHandler`](src/main/java/com/patientportal/presentation/exception/RecordsExceptionHandler.java) | Translates record access, validation, and insurance review errors into HTTP responses. |

### Security

| Type or module | Responsibility |
| --- | --- |
| [`SecurityConfig`](src/main/java/com/patientportal/presentation/security/SecurityConfig.java) | Configures stateless bearer authentication, API role checks, and the credential provider. |

## Application

### Appointment

| Type or module | Responsibility |
| --- | --- |
| [`AppointmentBookingService`](src/main/java/com/patientportal/application/appointment/AppointmentBookingService.java) | Accepts, rejects, and replaces offers and rechecks holds before confirmation. |
| [`AppointmentLifecycleService`](src/main/java/com/patientportal/application/appointment/AppointmentLifecycleService.java) | Cancels and reschedules confirmed bookings, records attendance, and serves upcoming and history views. |
| [`AppointmentRequestService`](src/main/java/com/patientportal/application/appointment/AppointmentRequestService.java) | Creates and edits patient-owned drafts, submits and validates requests, and routes them to referral, triage, or scheduling. |
| [`AppointmentSchedulingService`](src/main/java/com/patientportal/application/appointment/AppointmentSchedulingService.java) | Chooses the candidate search rule from the visit type and completed urgency assessment. |
| [`AutomaticAppointmentProposalService`](src/main/java/com/patientportal/application/appointment/AutomaticAppointmentProposalService.java) | Requests one candidate, secures a temporary hold, and publishes the offer. |
| [`BookingLocks`](src/main/java/com/patientportal/application/appointment/BookingLocks.java) | Defines the lock contract used to protect patient and resource updates. |
| [`CandidateRetries`](src/main/java/com/patientportal/application/appointment/CandidateRetries.java) | Retries candidate contention across transaction attempts and reuses the scoring outcome for identical input. |
| [`DemoEmergencyCriteria`](src/main/java/com/patientportal/application/appointment/DemoEmergencyCriteria.java) | Matches versioned demo warning patterns in the reason and symptoms and considers scoped denials. |
| [`ProposalHolds`](src/main/java/com/patientportal/application/appointment/ProposalHolds.java) | Creates, checks, expires, and matches temporary reservations for offers. |
| [`SlotGenerationService`](src/main/java/com/patientportal/application/appointment/SlotGenerationService.java) | Enumerates future start times, assembles feasible resources, and ranks candidate offers. |
| [`StaffAppointmentAccess`](src/main/java/com/patientportal/application/appointment/StaffAppointmentAccess.java) | Checks staff permissions and determines which appointments staff may see. |
| [`StaffAppointmentMonitoringService`](src/main/java/com/patientportal/application/appointment/StaffAppointmentMonitoringService.java) | Lists and counts submitted requests, resolves patient names, loads triage history, and coordinates authorized retries. |
| [`UpdateAppointmentDraftCommand`](src/main/java/com/patientportal/application/appointment/command/UpdateAppointmentDraftCommand.java) | Carries mapped draft inputs from the HTTP layer to the application service. |
| [`AppointmentAccessDeniedException`](src/main/java/com/patientportal/application/appointment/exception/AppointmentAccessDeniedException.java) | Signals that the caller lacks access to the appointment operation. |
| [`AppointmentNotFoundException`](src/main/java/com/patientportal/application/appointment/exception/AppointmentNotFoundException.java) | Signals an absent or intentionally hidden appointment. |

### Identity

| Type or module | Responsibility |
| --- | --- |
| [`AccountProvisioningService`](src/main/java/com/patientportal/application/identity/AccountProvisioningService.java) | Creates portal accounts for eligible existing patients or staff and hashes their passwords. |
| [`AuthenticatedUser`](src/main/java/com/patientportal/application/identity/AuthenticatedUser.java) | Carries the current account, linked holder, and roles as the authenticated principal. |
| [`AuthenticationService`](src/main/java/com/patientportal/application/identity/AuthenticationService.java) | Verifies credentials and reloads the current eligible account and holder on bearer requests. |
| [`PasswordHasher`](src/main/java/com/patientportal/application/identity/port/PasswordHasher.java) | Defines hashing and password verification operations used by identity services. |

### Notification

| Type or module | Responsibility |
| --- | --- |
| [`AppointmentReminderService`](src/main/java/com/patientportal/application/notification/AppointmentReminderService.java) | Rechecks a candidate booking and creates a due reminder. |
| [`NotificationAlerts`](src/main/java/com/patientportal/application/notification/NotificationAlerts.java) | Records appointment, reminder, and insurance event notifications. |
| [`NotificationPortalService`](src/main/java/com/patientportal/application/notification/NotificationPortalService.java) | Lists the patient's notification feed and reads or updates administrator reminder settings. |

### Patient

| Type or module | Responsibility |
| --- | --- |
| [`PatientProfileService`](src/main/java/com/patientportal/application/patient/PatientProfileService.java) | Reads the authenticated patient's profile and applies allowed contact updates. |
| [`PatientResourceCatalog`](src/main/java/com/patientportal/application/patient/PatientResourceCatalog.java) | Lists active doctors and facilities for appointment preference controls. |
| [`PatientAccessDeniedException`](src/main/java/com/patientportal/application/patient/exception/PatientAccessDeniedException.java) | Signals an account or ownership failure in a patient operation. |
| [`PatientNotFoundException`](src/main/java/com/patientportal/application/patient/exception/PatientNotFoundException.java) | Signals a missing patient record. |

### Records

| Type or module | Responsibility |
| --- | --- |
| [`InsuranceService`](src/main/java/com/patientportal/application/records/InsuranceService.java) | Handles patient submissions and ownership checks, the staff queue, and review decisions. |
| [`PatientRecordNotFoundException`](src/main/java/com/patientportal/application/records/PatientRecordNotFoundException.java) | Signals a missing or inaccessible patient record. |
| [`PatientRecordsService`](src/main/java/com/patientportal/application/records/PatientRecordsService.java) | Serves the authenticated patient's bills and lab reports with ownership checks. |
| [`RecordsAccess`](src/main/java/com/patientportal/application/records/RecordsAccess.java) | Centralizes patient and staff role checks for patient records and insurance. |

### Triage

| Type or module | Responsibility |
| --- | --- |
| [`AppointmentTriageService`](src/main/java/com/patientportal/application/triage/AppointmentTriageService.java) | Starts or retries an assessment, validates the score, records the outcome, and routes the appointment. |
| [`TriageEngine`](src/main/java/com/patientportal/application/triage/TriageEngine.java) | Defines the score operation and clinical input accepted by mock and FastAPI engines. |
| [`TriageEngineUnavailableException`](src/main/java/com/patientportal/application/triage/TriageEngineUnavailableException.java) | Signals an engine call failure so triage can persist pending review. |

## Domain

### Appointment

| Type or module | Responsibility |
| --- | --- |
| [`AppointmentStatusConflictException`](src/main/java/com/patientportal/domain/appointment/exception/AppointmentStatusConflictException.java) | Signals a disallowed appointment transition or stale action. |
| [`Appointment`](src/main/java/com/patientportal/domain/appointment/model/Appointment.java) | Owns appointment state, validates transitions, and links offers, bookings, and referrals. |
| [`AppointmentIntake`](src/main/java/com/patientportal/domain/appointment/model/AppointmentIntake.java) | Holds the visit type, reason, symptoms, and symptom duration. |
| [`AppointmentPreferences`](src/main/java/com/patientportal/domain/appointment/model/AppointmentPreferences.java) | Holds the preferred doctor, facility, date, and time window. |
| [`AppointmentProposal`](src/main/java/com/patientportal/domain/appointment/model/AppointmentProposal.java) | Represents one offered slot, assigned resources, and optional hold identity and deadline. |
| [`AppointmentState`](src/main/java/com/patientportal/domain/appointment/model/AppointmentState.java) | Carries the appointment snapshot used to restore the aggregate from persistence. |
| [`AppointmentStatus`](src/main/java/com/patientportal/domain/appointment/model/AppointmentStatus.java) | Enumerates lifecycle states and identifies terminal ones. |
| [`AppointmentSummary`](src/main/java/com/patientportal/domain/appointment/model/AppointmentSummary.java) | Projects appointment fields needed for list and monitoring views. |
| [`ClinicalContext`](src/main/java/com/patientportal/domain/appointment/model/ClinicalContext.java) | Holds age, pregnancy, medical history, medication information, and allergies. |
| [`ResourceRequirements`](src/main/java/com/patientportal/domain/appointment/model/ResourceRequirements.java) | Represents which resource types a visit needs. |
| [`ResourceType`](src/main/java/com/patientportal/domain/appointment/model/ResourceType.java) | Identifies a doctor, nurse, room, or facility. |
| [`SafetyReferral`](src/main/java/com/patientportal/domain/appointment/model/SafetyReferral.java) | Records the safety decision, criteria, timestamps, and guidance presentation receipt. |
| [`TimeSlot`](src/main/java/com/patientportal/domain/appointment/model/TimeSlot.java) | Represents a start and end time and checks duration, overlap, and whether a slot is future. |
| [`TriageConsent`](src/main/java/com/patientportal/domain/appointment/model/TriageConsent.java) | Keeps information confirmation separate from agreement to automated triage. |
| [`ValidationError`](src/main/java/com/patientportal/domain/appointment/model/ValidationError.java) | Associates a validation message with a field. |
| [`ValidationResult`](src/main/java/com/patientportal/domain/appointment/model/ValidationResult.java) | Collects validation errors and reports whether validation passed. |
| [`VisitType`](src/main/java/com/patientportal/domain/appointment/model/VisitType.java) | Defines appointment categories and whether each uses ML triage. |
| [`ClinicSchedulingPolicy`](src/main/java/com/patientportal/domain/appointment/policy/ClinicSchedulingPolicy.java) | Defines clinic days and hours, booking horizon, and modification cutoff. |
| [`VisitSchedulingPolicy`](src/main/java/com/patientportal/domain/appointment/policy/VisitSchedulingPolicy.java) | Maps visit types to appointment duration and required resource types. |
| [`AppointmentRepository`](src/main/java/com/patientportal/domain/appointment/repository/AppointmentRepository.java) | Defines the domain persistence operations for appointment data. |
| [`AppointmentValidationService`](src/main/java/com/patientportal/domain/appointment/service/AppointmentValidationService.java) | Validates patient contact details and scheduling constraints and checks confirmed patient overlaps. |
| [`AppointmentValidator`](src/main/java/com/patientportal/domain/appointment/validation/AppointmentValidator.java) | Checks intake, required clinical fields, medication consistency, preferences, and information confirmation. |

### Identity

| Type or module | Responsibility |
| --- | --- |
| [`AccountHolderType`](src/main/java/com/patientportal/domain/identity/model/AccountHolderType.java) | Identifies whether a portal account belongs to a patient or staff member. |
| [`AccountStatus`](src/main/java/com/patientportal/domain/identity/model/AccountStatus.java) | Defines account lifecycle states used by sign-in eligibility. |
| [`UserAccount`](src/main/java/com/patientportal/domain/identity/model/UserAccount.java) | Owns account identity, holder link, password hash, roles, and login eligibility. |
| [`UserRole`](src/main/java/com/patientportal/domain/identity/model/UserRole.java) | Defines PATIENT, OFFICE_STAFF, and ADMIN authorization roles. |
| [`UserAccountRepository`](src/main/java/com/patientportal/domain/identity/repository/UserAccountRepository.java) | Defines the domain persistence operations for portal user account data. |

### Notification

| Type or module | Responsibility |
| --- | --- |
| [`Notification`](src/main/java/com/patientportal/domain/notification/model/Notification.java) | Represents an in-portal alert with its event type, patient, and source. |
| [`ReminderSettings`](src/main/java/com/patientportal/domain/notification/model/ReminderSettings.java) | Stores and validates the reminder lead time. |
| [`NotificationRepository`](src/main/java/com/patientportal/domain/notification/repository/NotificationRepository.java) | Defines the domain persistence operations for notification data. |
| [`ReminderSettingsRepository`](src/main/java/com/patientportal/domain/notification/repository/ReminderSettingsRepository.java) | Defines the domain persistence operations for reminder settings data. |

### Patient

| Type or module | Responsibility |
| --- | --- |
| [`Address`](src/main/java/com/patientportal/domain/patient/model/Address.java) | Represents patient address fields. |
| [`EmergencyContact`](src/main/java/com/patientportal/domain/patient/model/EmergencyContact.java) | Represents the patient's emergency contact information. |
| [`Patient`](src/main/java/com/patientportal/domain/patient/model/Patient.java) | Owns the patient profile and contact information. |
| [`PatientRepository`](src/main/java/com/patientportal/domain/patient/repository/PatientRepository.java) | Defines the domain persistence operations for patient data. |

### Records

| Type or module | Responsibility |
| --- | --- |
| [`Bill`](src/main/java/com/patientportal/domain/records/model/Bill.java) | Represents a patient's bill for read-only display. |
| [`InsurancePolicy`](src/main/java/com/patientportal/domain/records/model/InsurancePolicy.java) | Owns submitted insurance data and the transition to a reviewed decision. |
| [`LabReport`](src/main/java/com/patientportal/domain/records/model/LabReport.java) | Represents a patient's lab report for read-only display. |
| [`BillRepository`](src/main/java/com/patientportal/domain/records/repository/BillRepository.java) | Defines the domain persistence operations for bill data. |
| [`InsurancePolicyRepository`](src/main/java/com/patientportal/domain/records/repository/InsurancePolicyRepository.java) | Defines the domain persistence operations for insurance policy data. |
| [`LabReportRepository`](src/main/java/com/patientportal/domain/records/repository/LabReportRepository.java) | Defines the domain persistence operations for lab report data. |

### Reservation

| Type or module | Responsibility |
| --- | --- |
| [`ResourceReservation`](src/main/java/com/patientportal/domain/reservation/model/ResourceReservation.java) | Owns temporary and confirmed allocation states, expiry, and release. |
| [`ResourceReservationStatus`](src/main/java/com/patientportal/domain/reservation/model/ResourceReservationStatus.java) | Enumerates HELD, RESERVED, RELEASED, and EXPIRED. |
| [`ResourceReservationRepository`](src/main/java/com/patientportal/domain/reservation/repository/ResourceReservationRepository.java) | Defines the domain persistence operations for resource reservation data. |

### Resource

| Type or module | Responsibility |
| --- | --- |
| [`Facility`](src/main/java/com/patientportal/domain/resource/model/Facility.java) | Represents a clinic location and its active state. |
| [`ResourceReference`](src/main/java/com/patientportal/domain/resource/model/ResourceReference.java) | Identifies a particular resource by type and ID. |
| [`Room`](src/main/java/com/patientportal/domain/resource/model/Room.java) | Represents a room and its owning facility and active state. |
| [`WorkingPeriod`](src/main/java/com/patientportal/domain/resource/model/WorkingPeriod.java) | Represents a working interval on a day of the week. |
| [`WorkingSchedule`](src/main/java/com/patientportal/domain/resource/model/WorkingSchedule.java) | Holds a resource's working periods and enforces schedule consistency. |
| [`FacilityRepository`](src/main/java/com/patientportal/domain/resource/repository/FacilityRepository.java) | Defines the domain persistence operations for facility data. |
| [`RoomRepository`](src/main/java/com/patientportal/domain/resource/repository/RoomRepository.java) | Defines the domain persistence operations for room data. |
| [`WorkingScheduleRepository`](src/main/java/com/patientportal/domain/resource/repository/WorkingScheduleRepository.java) | Defines the domain persistence operations for working schedule data. |
| [`ResourceAvailabilityService`](src/main/java/com/patientportal/domain/resource/service/ResourceAvailabilityService.java) | Checks clinic hours, active catalog entries, full-slot coverage, and overlapping reservations. |

### Staff

| Type or module | Responsibility |
| --- | --- |
| [`Staff`](src/main/java/com/patientportal/domain/staff/model/Staff.java) | Represents a staff member, their type, and whether they are active. |
| [`StaffType`](src/main/java/com/patientportal/domain/staff/model/StaffType.java) | Distinguishes staff types such as doctor and nurse, independently of portal security roles. |
| [`StaffRepository`](src/main/java/com/patientportal/domain/staff/repository/StaffRepository.java) | Defines the domain persistence operations for staff data. |

### Triage

| Type or module | Responsibility |
| --- | --- |
| [`TriageAssessment`](src/main/java/com/patientportal/domain/triage/model/TriageAssessment.java) | Owns the assessment state, result, retries, and audit history. |
| [`TriageAssessmentStatus`](src/main/java/com/patientportal/domain/triage/model/TriageAssessmentStatus.java) | Defines assessment states such as pending review and completed. |
| [`TriageAuditEntry`](src/main/java/com/patientportal/domain/triage/model/TriageAuditEntry.java) | Records one timestamped assessment event and any associated reason. |
| [`TriageAuditEvent`](src/main/java/com/patientportal/domain/triage/model/TriageAuditEvent.java) | Names events such as start, retry, completion, and referral. |
| [`TriageReasonCode`](src/main/java/com/patientportal/domain/triage/model/TriageReasonCode.java) | Defines audit reason codes for outcomes such as unavailable or invalid scoring. |
| [`TriageResult`](src/main/java/com/patientportal/domain/triage/model/TriageResult.java) | Holds a valid urgency score and exposes its derived band. |
| [`UrgencyBand`](src/main/java/com/patientportal/domain/triage/model/UrgencyBand.java) | Defines ROUTINE, SOON, URGENT, and EMERGENCY. |
| [`UrgencyScore`](src/main/java/com/patientportal/domain/triage/model/UrgencyScore.java) | Validates the 0–100 score and derives its urgency band. |
| [`TriageAssessmentRepository`](src/main/java/com/patientportal/domain/triage/repository/TriageAssessmentRepository.java) | Defines the domain persistence operations for triage assessment data. |

## Infrastructure

### Initialization

| Type or module | Responsibility |
| --- | --- |
| [`DemoAccountInitializer`](src/main/java/com/patientportal/infrastructure/initialization/DemoAccountInitializer.java) | Provisions synthetic patient and staff accounts through the account service. |
| [`DemoPatientInitializer`](src/main/java/com/patientportal/infrastructure/initialization/DemoPatientInitializer.java) | Seeds synthetic patient profiles for local development. |
| [`DemoRecordsInitializer`](src/main/java/com/patientportal/infrastructure/initialization/DemoRecordsInitializer.java) | Seeds synthetic bills, lab reports, and insurance data. |
| [`DemoResourceInitializer`](src/main/java/com/patientportal/infrastructure/initialization/DemoResourceInitializer.java) | Seeds local clinic facilities, rooms, and resource working schedules. |
| [`DemoStaffInitializer`](src/main/java/com/patientportal/infrastructure/initialization/DemoStaffInitializer.java) | Seeds synthetic clinical and office staff records. |

### In-memory persistence

| Type or module | Responsibility |
| --- | --- |
| [`InMemoryPatientRepository`](src/main/java/com/patientportal/infrastructure/persistence/InMemoryPatientRepository.java) | Stores and retrieves patient data in memory for isolated use. |
| [`InMemoryUserAccountRepository`](src/main/java/com/patientportal/infrastructure/persistence/InMemoryUserAccountRepository.java) | Stores and retrieves portal user account data in memory for isolated use. |
| [`InMemoryAppointmentRepository`](src/main/java/com/patientportal/infrastructure/persistence/memory/InMemoryAppointmentRepository.java) | Stores and retrieves appointment data in memory for isolated use. |
| [`InMemoryStaffRepository`](src/main/java/com/patientportal/infrastructure/persistence/memory/InMemoryStaffRepository.java) | Stores and retrieves staff data in memory for isolated use. |

### PostgreSQL appointment

| Type or module | Responsibility |
| --- | --- |
| [`PostgresAppointmentRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/adapter/PostgresAppointmentRepository.java) | Implements the domain appointment repository using PostgreSQL-backed JPA queries and persistence. |
| [`AppointmentJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/AppointmentJpaEntity.java) | Maps appointment data to the PostgreSQL schema through JPA. |
| [`AppointmentJpaValues`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/AppointmentJpaValues.java) | Groups embedded appointment persistence values and timestamp precision handling. |
| [`SafetyReferralEmbeddable`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/SafetyReferralEmbeddable.java) | Maps safety referral fields inside the owning JPA entity or collection. |
| [`AppointmentMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/mapper/AppointmentMapper.java) | Converts between the appointment domain model and its JPA representation. |
| [`AppointmentJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/repository/AppointmentJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for appointment rows. |

### PostgreSQL identity

| Type or module | Responsibility |
| --- | --- |
| [`PostgresUserAccountRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/identity/adapter/PostgresUserAccountRepository.java) | Implements the domain portal user account repository using PostgreSQL-backed JPA queries and persistence. |
| [`UserAccountJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/identity/entity/UserAccountJpaEntity.java) | Maps portal user account data to the PostgreSQL schema through JPA. |
| [`UserAccountMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/identity/mapper/UserAccountMapper.java) | Converts between the portal user account domain model and its JPA representation. |
| [`UserAccountJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/identity/repository/UserAccountJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for portal user account rows. |

### PostgreSQL notification

| Type or module | Responsibility |
| --- | --- |
| [`PostgresNotificationRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/notification/adapter/PostgresNotificationRepository.java) | Implements the domain notification repository using PostgreSQL-backed JPA queries and persistence. |
| [`PostgresReminderSettingsRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/notification/adapter/PostgresReminderSettingsRepository.java) | Implements the domain reminder settings repository using PostgreSQL-backed JPA queries and persistence. |
| [`NotificationJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/notification/entity/NotificationJpaEntity.java) | Maps notification data to the PostgreSQL schema through JPA. |
| [`ReminderSettingsJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/notification/entity/ReminderSettingsJpaEntity.java) | Maps reminder settings data to the PostgreSQL schema through JPA. |
| [`NotificationMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/notification/mapper/NotificationMapper.java) | Converts between the notification domain model and its JPA representation. |
| [`NotificationJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/notification/repository/NotificationJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for notification rows. |
| [`ReminderSettingsJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/notification/repository/ReminderSettingsJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for reminder settings rows. |

### PostgreSQL patient

| Type or module | Responsibility |
| --- | --- |
| [`PostgresPatientRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/patient/adapter/PostgresPatientRepository.java) | Implements the domain patient repository using PostgreSQL-backed JPA queries and persistence. |
| [`AddressEmbeddable`](src/main/java/com/patientportal/infrastructure/persistence/postgres/patient/entity/AddressEmbeddable.java) | Maps address fields inside the owning JPA entity or collection. |
| [`EmergencyContactEmbeddable`](src/main/java/com/patientportal/infrastructure/persistence/postgres/patient/entity/EmergencyContactEmbeddable.java) | Maps emergency contact fields inside the owning JPA entity or collection. |
| [`PatientJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/patient/entity/PatientJpaEntity.java) | Maps patient data to the PostgreSQL schema through JPA. |
| [`PatientMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/patient/mapper/PatientMapper.java) | Converts between the patient domain model and its JPA representation. |
| [`PatientJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/patient/repository/PatientJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for patient rows. |

### PostgreSQL records

| Type or module | Responsibility |
| --- | --- |
| [`PostgresBillRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/adapter/PostgresBillRepository.java) | Implements the domain bill repository using PostgreSQL-backed JPA queries and persistence. |
| [`PostgresInsurancePolicyRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/adapter/PostgresInsurancePolicyRepository.java) | Implements the domain insurance policy repository using PostgreSQL-backed JPA queries and persistence. |
| [`PostgresLabReportRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/adapter/PostgresLabReportRepository.java) | Implements the domain lab report repository using PostgreSQL-backed JPA queries and persistence. |
| [`BillJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/entity/BillJpaEntity.java) | Maps bill data to the PostgreSQL schema through JPA. |
| [`InsurancePolicyJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/entity/InsurancePolicyJpaEntity.java) | Maps insurance policy data to the PostgreSQL schema through JPA. |
| [`LabReportJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/entity/LabReportJpaEntity.java) | Maps lab report data to the PostgreSQL schema through JPA. |
| [`BillMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/mapper/BillMapper.java) | Converts between the bill domain model and its JPA representation. |
| [`InsurancePolicyMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/mapper/InsurancePolicyMapper.java) | Converts between the insurance policy domain model and its JPA representation. |
| [`LabReportMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/mapper/LabReportMapper.java) | Converts between the lab report domain model and its JPA representation. |
| [`BillJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/repository/BillJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for bill rows. |
| [`InsurancePolicyJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/repository/InsurancePolicyJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for insurance policy rows. |
| [`LabReportJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/records/repository/LabReportJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for lab report rows. |

### PostgreSQL reservation

| Type or module | Responsibility |
| --- | --- |
| [`PostgresBookingLocks`](src/main/java/com/patientportal/infrastructure/persistence/postgres/reservation/adapter/PostgresBookingLocks.java) | Acquires PostgreSQL transaction advisory locks in patient-first, sorted resource order. |
| [`PostgresResourceReservationRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/reservation/adapter/PostgresResourceReservationRepository.java) | Implements the domain resource reservation repository using PostgreSQL-backed JPA queries and persistence. |
| [`ResourceReservationJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/reservation/entity/ResourceReservationJpaEntity.java) | Maps resource reservation data to the PostgreSQL schema through JPA. |
| [`ResourceReservationMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/reservation/mapper/ResourceReservationMapper.java) | Converts between the resource reservation domain model and its JPA representation. |
| [`ResourceReservationJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/reservation/repository/ResourceReservationJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for resource reservation rows. |

### PostgreSQL resource

| Type or module | Responsibility |
| --- | --- |
| [`PostgresFacilityRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/adapter/PostgresFacilityRepository.java) | Implements the domain facility repository using PostgreSQL-backed JPA queries and persistence. |
| [`PostgresRoomRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/adapter/PostgresRoomRepository.java) | Implements the domain room repository using PostgreSQL-backed JPA queries and persistence. |
| [`PostgresWorkingScheduleRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/adapter/PostgresWorkingScheduleRepository.java) | Implements the domain working schedule repository using PostgreSQL-backed JPA queries and persistence. |
| [`FacilityJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/entity/FacilityJpaEntity.java) | Maps facility data to the PostgreSQL schema through JPA. |
| [`RoomJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/entity/RoomJpaEntity.java) | Maps room data to the PostgreSQL schema through JPA. |
| [`WorkingPeriodEmbeddable`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/entity/WorkingPeriodEmbeddable.java) | Maps working period fields inside the owning JPA entity or collection. |
| [`WorkingScheduleJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/entity/WorkingScheduleJpaEntity.java) | Maps working schedule data to the PostgreSQL schema through JPA. |
| [`WorkingScheduleJpaId`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/entity/WorkingScheduleJpaId.java) | Provides the composite JPA identity for the schedule's resource type and ID. |
| [`FacilityMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/mapper/FacilityMapper.java) | Converts between the facility domain model and its JPA representation. |
| [`RoomMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/mapper/RoomMapper.java) | Converts between the room domain model and its JPA representation. |
| [`WorkingScheduleMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/mapper/WorkingScheduleMapper.java) | Converts between the working schedule domain model and its JPA representation. |
| [`FacilityJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/repository/FacilityJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for facility rows. |
| [`RoomJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/repository/RoomJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for room rows. |
| [`WorkingScheduleJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/resource/repository/WorkingScheduleJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for working schedule rows. |

### PostgreSQL staff

| Type or module | Responsibility |
| --- | --- |
| [`PostgresStaffRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/staff/adapter/PostgresStaffRepository.java) | Implements the domain staff repository using PostgreSQL-backed JPA queries and persistence. |
| [`StaffJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/staff/entity/StaffJpaEntity.java) | Maps staff data to the PostgreSQL schema through JPA. |
| [`StaffMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/staff/mapper/StaffMapper.java) | Converts between the staff domain model and its JPA representation. |
| [`StaffJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/staff/repository/StaffJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for staff rows. |

### PostgreSQL triage

| Type or module | Responsibility |
| --- | --- |
| [`PostgresTriageAssessmentRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/triage/adapter/PostgresTriageAssessmentRepository.java) | Implements the domain triage assessment repository using PostgreSQL-backed JPA queries and persistence. |
| [`TriageAssessmentJpaEntity`](src/main/java/com/patientportal/infrastructure/persistence/postgres/triage/entity/TriageAssessmentJpaEntity.java) | Maps triage assessment data to the PostgreSQL schema through JPA. |
| [`TriageAuditEntryEmbeddable`](src/main/java/com/patientportal/infrastructure/persistence/postgres/triage/entity/TriageAuditEntryEmbeddable.java) | Maps triage audit entry fields inside the owning JPA entity or collection. |
| [`TriageAssessmentMapper`](src/main/java/com/patientportal/infrastructure/persistence/postgres/triage/mapper/TriageAssessmentMapper.java) | Converts between the triage assessment domain model and its JPA representation. |
| [`TriageAssessmentJpaRepository`](src/main/java/com/patientportal/infrastructure/persistence/postgres/triage/repository/TriageAssessmentJpaRepository.java) | Declares Spring Data JPA queries and CRUD operations for triage assessment rows. |

### Scheduling

| Type or module | Responsibility |
| --- | --- |
| [`AppointmentReminderJob`](src/main/java/com/patientportal/infrastructure/scheduling/AppointmentReminderJob.java) | Runs the hourly reminder scan and delegates eligible candidates to the reminder service. |
| [`ProposalHoldExpiryJob`](src/main/java/com/patientportal/infrastructure/scheduling/ProposalHoldExpiryJob.java) | Scans in bounded batches for overdue holds on a one-minute fixed delay. |

### Security

| Type or module | Responsibility |
| --- | --- |
| [`BCryptPasswordHasher`](src/main/java/com/patientportal/infrastructure/security/BCryptPasswordHasher.java) | Implements the password port using BCrypt for hashing and matching. |
| [`JwtAccessTokens`](src/main/java/com/patientportal/infrastructure/security/JwtAccessTokens.java) | Issues and validates signed HS256 access tokens with a 15-minute lifetime. |
| [`PortalAuthenticationProvider`](src/main/java/com/patientportal/infrastructure/security/PortalAuthenticationProvider.java) | Connects Spring Security's credential login to the application service and builds authorities. |
| [`PortalJwtAuthenticationConverter`](src/main/java/com/patientportal/infrastructure/security/PortalJwtAuthenticationConverter.java) | Resolves the bearer token subject to the current account and authorities. |

### Triage

| Type or module | Responsibility |
| --- | --- |
| [`FastApiTriageEngine`](src/main/java/com/patientportal/infrastructure/triage/FastApiTriageEngine.java) | Calls the loopback prediction service through RestClient and validates its score-only response. |
| [`MockTriageEngine`](src/main/java/com/patientportal/infrastructure/triage/MockTriageEngine.java) | Provides the default deterministic triage score of 50. |
| [`TriageEngineConfig`](src/main/java/com/patientportal/infrastructure/triage/TriageEngineConfig.java) | Selects the mock or opt-in dev FastAPI engine and validates loopback settings and timeouts. |

## Named nested Java production types

| Nested type | Responsibility |
| --- | --- |
| [`AdminReminderSettingsController.SettingsResponse`](src/main/java/com/patientportal/presentation/controller/AdminReminderSettingsController.java) | Current reminder lead-time API response. |
| [`AdminReminderSettingsController.UpdateSettings`](src/main/java/com/patientportal/presentation/controller/AdminReminderSettingsController.java) | Validated reminder lead-time update payload. |
| [`AppointmentDraftFields.Intake`](src/main/java/com/patientportal/presentation/dto/AppointmentDraftFields.java) | Visit type, reason, symptoms, and duration. |
| [`AppointmentDraftFields.Clinical`](src/main/java/com/patientportal/presentation/dto/AppointmentDraftFields.java) | Age, pregnancy, conditions, medication information, and allergies. |
| [`AppointmentDraftFields.Preferences`](src/main/java/com/patientportal/presentation/dto/AppointmentDraftFields.java) | Preferred resources, date, and time window. |
| [`AppointmentDraftFields.Resources`](src/main/java/com/patientportal/presentation/dto/AppointmentDraftFields.java) | Resource requirement values or their presence marker. |
| [`AppointmentDraftFields.Consent`](src/main/java/com/patientportal/presentation/dto/AppointmentDraftFields.java) | Information confirmation and ML consent values. |
| [`AppointmentDraftFields.InvalidDraftException`](src/main/java/com/patientportal/presentation/dto/AppointmentDraftFields.java) | Signals that the draft payload cannot be mapped to valid domain values. |
| [`AppointmentJpaRepository.ReminderCandidateRow`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/repository/AppointmentJpaRepository.java) | Spring Data projection for reminder candidates. |
| [`AppointmentJpaRepository.StatusCount`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/repository/AppointmentJpaRepository.java) | Spring Data projection for appointment status counts. |
| [`AppointmentJpaValues.Intake`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/AppointmentJpaValues.java) | Embedded persistence representation of appointment intake. |
| [`AppointmentJpaValues.Clinical`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/AppointmentJpaValues.java) | Embedded persistence representation of appointment clinical. |
| [`AppointmentJpaValues.Preferences`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/AppointmentJpaValues.java) | Embedded persistence representation of appointment preferences. |
| [`AppointmentJpaValues.Resources`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/AppointmentJpaValues.java) | Embedded persistence representation of appointment resources. |
| [`AppointmentJpaValues.Consent`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/AppointmentJpaValues.java) | Embedded persistence representation of appointment consent. |
| [`AppointmentJpaValues.Proposal`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/AppointmentJpaValues.java) | Embedded offered slot, assigned resources, and hold data. |
| [`AppointmentJpaValues.Error`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/AppointmentJpaValues.java) | Embedded appointment validation error. |
| [`AppointmentJpaValues.PreciseTimestamp`](src/main/java/com/patientportal/infrastructure/persistence/postgres/appointment/entity/AppointmentJpaValues.java) | Embedded timestamp with additional nanosecond precision. |
| [`AppointmentRepository.ReminderCandidate`](src/main/java/com/patientportal/domain/appointment/repository/AppointmentRepository.java) | Appointment and patient IDs used to recheck a due reminder. |
| [`AppointmentRepository.AppointmentPage`](src/main/java/com/patientportal/domain/appointment/repository/AppointmentRepository.java) | Page of appointment summaries and the total result count. |
| [`AppointmentResponse.EmergencyGuidance`](src/main/java/com/patientportal/presentation/dto/response/AppointmentResponse.java) | Patient-facing guidance for a safety referral. |
| [`AppointmentResponse.Lifecycle`](src/main/java/com/patientportal/presentation/dto/response/AppointmentResponse.java) | Booking lifecycle fields, including cancellation or reschedule information. |
| [`AppointmentResponse.ConfirmedBooking`](src/main/java/com/patientportal/presentation/dto/response/AppointmentResponse.java) | Confirmed number, timestamp, and booked slot. |
| [`AppointmentResponse.PatientProposal`](src/main/java/com/patientportal/presentation/dto/response/AppointmentResponse.java) | Patient-facing slot, resource, and hold deadline fields. |
| [`AppointmentResponse.FieldError`](src/main/java/com/patientportal/presentation/dto/response/AppointmentResponse.java) | One field and its validation message. |
| [`CandidateRetries.Attempt`](src/main/java/com/patientportal/application/appointment/CandidateRetries.java) | Request-local retry bookkeeping and cached scoring outcome. |
| [`CandidateRetries.CandidateLost`](src/main/java/com/patientportal/application/appointment/CandidateRetries.java) | Internal contention signal to start another transaction attempt. |
| [`DemoEmergencyCriteria.Criterion`](src/main/java/com/patientportal/application/appointment/DemoEmergencyCriteria.java) | Versioned screening-rule entry with an ID and phrase pattern. |
| [`InsurancePolicy.Status`](src/main/java/com/patientportal/domain/records/model/InsurancePolicy.java) | Insurance submission and review states. |
| [`InsurancePolicy.InsuranceReviewConflictException`](src/main/java/com/patientportal/domain/records/model/InsurancePolicy.java) | Signals an insurance review transition conflict. |
| [`InsurancePolicyRepository.PendingPage`](src/main/java/com/patientportal/domain/records/repository/InsurancePolicyRepository.java) | Page of pending insurance policies and total count. |
| [`InsuranceResponse.Detail`](src/main/java/com/patientportal/presentation/dto/response/InsuranceResponse.java) | Staff insurance details with membership and review information. |
| [`InsuranceResponse.Queue`](src/main/java/com/patientportal/presentation/dto/response/InsuranceResponse.java) | Paginated insurance review queue response. |
| [`LabReportResponse.Summary`](src/main/java/com/patientportal/presentation/dto/response/LabReportResponse.java) | Compact lab-report list entry. |
| [`Notification.Type`](src/main/java/com/patientportal/domain/notification/model/Notification.java) | Supported alert event types. |
| [`NotificationRepository.FeedPage`](src/main/java/com/patientportal/domain/notification/repository/NotificationRepository.java) | Page of notifications and total count. |
| [`NotificationResponse.Page`](src/main/java/com/patientportal/presentation/dto/response/NotificationResponse.java) | Paginated notification response and total count. |
| [`PatientResourceCatalogController.DoctorOption`](src/main/java/com/patientportal/presentation/controller/PatientResourceCatalogController.java) | Doctor ID, display name, and specialization for preference selection. |
| [`PatientResourceCatalogController.FacilityOption`](src/main/java/com/patientportal/presentation/controller/PatientResourceCatalogController.java) | Facility ID and display name for preference selection. |
| [`StaffAppointmentMonitoringService.SearchOutcome`](src/main/java/com/patientportal/application/appointment/StaffAppointmentMonitoringService.java) | Appointment page and patient-name lookup for staff results. |
| [`StaffAppointmentMonitoringService.DetailOutcome`](src/main/java/com/patientportal/application/appointment/StaffAppointmentMonitoringService.java) | Appointment and optional current patient name for staff details. |
| [`StaffAppointmentMonitoringService.RetryOutcome`](src/main/java/com/patientportal/application/appointment/StaffAppointmentMonitoringService.java) | Updated staff detail and assessments after triage retry. |
| [`StaffAppointmentResponse.SafetyReferralAudit`](src/main/java/com/patientportal/presentation/dto/response/StaffAppointmentResponse.java) | Staff-facing safety decision and guidance timestamps. |
| [`StaffAppointmentResponse.Dashboard`](src/main/java/com/patientportal/presentation/dto/response/StaffAppointmentResponse.java) | Staff appointment counts and total. |
| [`StaffAppointmentResponse.SearchPage`](src/main/java/com/patientportal/presentation/dto/response/StaffAppointmentResponse.java) | Staff appointment search results and pagination metadata. |
| [`StaffAppointmentResponse.Retry`](src/main/java/com/patientportal/presentation/dto/response/StaffAppointmentResponse.java) | Updated staff appointment and assessments returned after retry. |
| [`StaffAppointmentResponse.Triage`](src/main/java/com/patientportal/presentation/dto/response/StaffAppointmentResponse.java) | Staff-facing assessment status, result, and audit history. |
| [`StaffAppointmentResponse.AuditEvent`](src/main/java/com/patientportal/presentation/dto/response/StaffAppointmentResponse.java) | One event in the staff assessment response. |
| [`TriageEngine.Input`](src/main/java/com/patientportal/application/triage/TriageEngine.java) | Clinical-only request passed to either triage engine. |
| [`VisitSchedulingPolicy.Rule`](src/main/java/com/patientportal/domain/appointment/policy/VisitSchedulingPolicy.java) | Required resources and duration for one visit type. |

## Frontend modules

React is organized around function components and hooks. The table lists module names, including files that export several related components.

| Type or module | Responsibility |
| --- | --- |
| [`App`](frontend/src/App.tsx) | Declares routes, role-based route guards, and the common portal layout and navigation. |
| [`AdminDashboardPage`](frontend/src/admin/AdminDashboardPage.tsx) | Displays administration options and manages reminder lead time. |
| [`AppointmentBookingsPage`](frontend/src/appointments/AppointmentBookingsPage.tsx) | Displays upcoming bookings or booking history. |
| [`AppointmentDraftForm`](frontend/src/appointments/AppointmentDraftForm.tsx) | Collects visit, preferences, clinical fields, and consent with visit-specific controls. |
| [`AppointmentRequestDetails`](frontend/src/appointments/AppointmentRequestDetails.tsx) | Displays validation errors, offers, deadlines, and booking details. |
| [`AppointmentRequestPage`](frontend/src/appointments/AppointmentRequestPage.tsx) | Loads request details and coordinates saves, submissions, and patient actions. |
| [`AppointmentRequestsPage`](frontend/src/appointments/AppointmentRequestsPage.tsx) | Lists the patient's requests and creates a new draft. |
| [`BookingActions`](frontend/src/appointments/BookingActions.tsx) | Renders cancellation and replacement selection for rescheduling. |
| [`DeleteDraftAction`](frontend/src/appointments/DeleteDraftAction.tsx) | Offers a confirmation action for deleting an eligible draft. |
| [`appointmentDisplay`](frontend/src/appointments/appointmentDisplay.ts) | Formats appointment statuses, slots, and dates for display. |
| [`appointmentRequests`](frontend/src/appointments/appointmentRequests.ts) | Defines appointment HTTP operations, routes, and API types. |
| [`useProposalExpiry`](frontend/src/appointments/useProposalExpiry.ts) | Tracks the offer deadline for the UI. |
| [`AuthProvider`](frontend/src/auth/AuthProvider.tsx) | Maintains the in-memory session, verifies the selected portal role, and handles bearer headers, expiry, and logout. |
| [`SignIn`](frontend/src/auth/SignIn.tsx) | Renders and submits the shared patient and staff sign-in form. |
| [`api`](frontend/src/auth/api.ts) | Defines the shared Axios client and common authentication payload types. |
| [`authContext`](frontend/src/auth/authContext.ts) | Defines the React authentication context and hook. |
| [`loginPortals`](frontend/src/auth/loginPortals.ts) | Defines patient and staff sign-in routes and their accepted roles. |
| [`main`](frontend/src/main.tsx) | Mounts the React application, router, and authentication provider. |
| [`PatientBillPages`](frontend/src/patient/PatientBillPages.tsx) | Renders the patient's read-only bill list and details. |
| [`PatientDashboardPage`](frontend/src/patient/PatientDashboardPage.tsx) | Loads patient dashboard data and presents links, summaries, and pending actions. |
| [`PatientInsurancePages`](frontend/src/patient/PatientInsurancePages.tsx) | Lists patient policies and supports submission and detail views. |
| [`PatientLabReportPages`](frontend/src/patient/PatientLabReportPages.tsx) | Renders the patient's read-only lab-report list and details. |
| [`PatientNotificationsPage`](frontend/src/patient/PatientNotificationsPage.tsx) | Loads and displays notifications in the patient's feed. |
| [`PatientProfilePage`](frontend/src/patient/PatientProfilePage.tsx) | Shows the profile and submits contact updates. |
| [`PatientRecordFields`](frontend/src/patient/PatientRecordFields.tsx) | Renders common record detail fields. |
| [`PatientRecordsLayout`](frontend/src/patient/PatientRecordsLayout.tsx) | Hosts the patient record pages and shared navigation. |
| [`PatientResourceStatus`](frontend/src/patient/PatientResourceStatus.tsx) | Displays feedback for patient data loading, failures, and empty results. |
| [`patientResources`](frontend/src/patient/patientResources.ts) | Defines shared patient endpoints, types, and resource helpers. |
| [`usePatientResource`](frontend/src/patient/usePatientResource.ts) | Loads patient or staff resources and manages fetch state. |
| [`usePatientWrite`](frontend/src/patient/usePatientWrite.ts) | Coordinates client-side write state and success or failure handling. |
| [`StaffAppointmentDetailPage`](frontend/src/staff/StaffAppointmentDetailPage.tsx) | Displays appointment, patient, and triage details and provides retry and attendance actions. |
| [`StaffDashboardPage`](frontend/src/staff/StaffDashboardPage.tsx) | Loads staff counts and paginated appointment monitoring results. |
| [`StaffInsurancePages`](frontend/src/staff/StaffInsurancePages.tsx) | Displays the insurance queue and submits review decisions. |
| [`StaffPagination`](frontend/src/staff/StaffPagination.tsx) | Provides paging controls for staff results. |
| [`staffResources`](frontend/src/staff/staffResources.ts) | Defines staff routes, response types, and write operations. |

## FastAPI and the saved model

| Type or module | Responsibility |
| --- | --- |
| [`PredictionInput`](ai-triage/api/app.py) | Validates the flat clinical request, including the medication flag and list. |
| [`PredictionOutput`](ai-triage/api/app.py) | Defines the score-only success response. |
| [`app.py`](ai-triage/api/app.py) | Loads the local demo bundle at startup, serves `POST /predict`, and sanitizes request and inference errors. |
| [`inference.py`](ai-triage/model/random_forest_text_age/inference.py) | Adapts the input, reloads the saved bundle, applies fitted preprocessing, and predicts bands. |
| [`PredictTests`](ai-triage/api/test_app.py) | Verifies scoring, validation, startup, and failure handling. |

## Java tests and test support

| Type or module | Responsibility |
| --- | --- |
| [`DemoProfileInitializationTest`](src/test/java/com/patientportal/DemoProfileInitializationTest.java) | Checks that demo initialization requires the explicit development profile. |
| [`AppointmentSchedulingServiceTest`](src/test/java/com/patientportal/application/appointment/AppointmentSchedulingServiceTest.java) | Checks urgency-specific search and referrals when no urgent slot exists. |
| [`AutomaticAppointmentProposalServiceTest`](src/test/java/com/patientportal/application/appointment/AutomaticAppointmentProposalServiceTest.java) | Checks candidate selection, proposal creation, and hold-related behavior. |
| [`DemoEmergencyCriteriaTest`](src/test/java/com/patientportal/application/appointment/DemoEmergencyCriteriaTest.java) | Checks warning recognition, negation, and ambiguous wording. |
| [`SlotGenerationServiceTest`](src/test/java/com/patientportal/application/appointment/SlotGenerationServiceTest.java) | Checks candidate building, availability, resource selection, and ranking. |
| [`AppointmentReminderJobTest`](src/test/java/com/patientportal/application/notification/AppointmentReminderJobTest.java) | Checks reminder generation and scheduled eligibility behavior. |
| [`AppointmentTriageServiceTest`](src/test/java/com/patientportal/application/triage/AppointmentTriageServiceTest.java) | Checks scoring, status transitions, pending outcomes, and retry rules. |
| [`VisitSchedulingPolicyTest`](src/test/java/com/patientportal/domain/appointment/policy/VisitSchedulingPolicyTest.java) | Checks the duration and resources required by each visit type. |
| [`NotificationTest`](src/test/java/com/patientportal/domain/notification/NotificationTest.java) | Checks notification construction and domain rules. |
| [`InsurancePolicyTest`](src/test/java/com/patientportal/domain/records/InsurancePolicyTest.java) | Checks insurance submission and review transitions. |
| [`ResourceReservationTest`](src/test/java/com/patientportal/domain/reservation/model/ResourceReservationTest.java) | Checks reservation state transitions, expiry, and overlap behavior. |
| [`ResourceCatalogTest`](src/test/java/com/patientportal/domain/resource/model/ResourceCatalogTest.java) | Checks resource catalog domain rules. |
| [`WorkingScheduleTest`](src/test/java/com/patientportal/domain/resource/model/WorkingScheduleTest.java) | Checks working-period and schedule constraints. |
| [`ResourceAvailabilityServiceTest`](src/test/java/com/patientportal/domain/resource/service/ResourceAvailabilityServiceTest.java) | Checks full-slot coverage, active resources, and reservation conflicts. |
| [`TriageAssessmentTest`](src/test/java/com/patientportal/domain/triage/model/TriageAssessmentTest.java) | Checks assessment transitions and audit history. |
| [`TriageValueObjectsTest`](src/test/java/com/patientportal/domain/triage/model/TriageValueObjectsTest.java) | Checks urgency scores, bands, and audit/result value rules. |
| [`PostgresDemoResourceInitializerTest`](src/test/java/com/patientportal/infrastructure/initialization/PostgresDemoResourceInitializerTest.java) | Checks resource seeding and persistence against PostgreSQL. |
| [`PatientAppointmentApiTest`](src/test/java/com/patientportal/infrastructure/persistence/postgres/appointment/PatientAppointmentApiTest.java) | Exercises appointment and staff API behavior with security and PostgreSQL, including contention and reservations. |
| [`PostgresAppointmentRepositoryTest`](src/test/java/com/patientportal/infrastructure/persistence/postgres/appointment/PostgresAppointmentRepositoryTest.java) | Checks appointment persistence, rehydration, and repository behavior. |
| [`PatientRecordsApiTest`](src/test/java/com/patientportal/infrastructure/persistence/postgres/records/PatientRecordsApiTest.java) | Checks patient records, insurance, and related access rules through the API. |
| [`PostgresResourceReservationRepositoryTest`](src/test/java/com/patientportal/infrastructure/persistence/postgres/reservation/PostgresResourceReservationRepositoryTest.java) | Checks reservation persistence and resource queries. |
| [`PostgresUrgencySchedulingTest`](src/test/java/com/patientportal/infrastructure/persistence/postgres/reservation/PostgresUrgencySchedulingTest.java) | Checks urgency-driven scheduling through PostgreSQL-backed components. |
| [`PostgresResourceRepositoryTest`](src/test/java/com/patientportal/infrastructure/persistence/postgres/resource/PostgresResourceRepositoryTest.java) | Checks facility, room, and schedule persistence. |
| [`PostgresAppointmentTriageServiceTest`](src/test/java/com/patientportal/infrastructure/persistence/postgres/triage/PostgresAppointmentTriageServiceTest.java) | Checks transactional triage and scheduling with PostgreSQL. |
| [`PostgresTriageAssessmentRepositoryTest`](src/test/java/com/patientportal/infrastructure/persistence/postgres/triage/PostgresTriageAssessmentRepositoryTest.java) | Checks assessment and audit-entry persistence. |
| [`JwtAuthenticationAcceptanceTest`](src/test/java/com/patientportal/infrastructure/security/JwtAuthenticationAcceptanceTest.java) | Checks bearer authentication, expiry, role checks, and ownership. |
| [`FastApiTriageEngineTest`](src/test/java/com/patientportal/infrastructure/triage/FastApiTriageEngineTest.java) | Checks engine selection, remote scoring, timeout and response contracts, and optional live FastAPI. |
| [`TriageHttpStub`](src/test/java/com/patientportal/infrastructure/triage/TriageHttpStub.java) | Runs a local HTTP stub that records prediction requests and controls scores, errors, or delays. |
