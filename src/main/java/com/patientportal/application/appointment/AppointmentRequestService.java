package com.patientportal.application.appointment;

import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.application.appointment.command.UpdateAppointmentDraftCommand;
import com.patientportal.application.appointment.exception.AppointmentAccessDeniedException;
import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.triage.AppointmentTriageService;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentSummary;
import com.patientportal.domain.appointment.model.TriageConsent;
import com.patientportal.domain.appointment.model.ValidationResult;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.service.AppointmentValidationService;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserAccount;
import com.patientportal.domain.identity.model.UserRole;

import com.patientportal.domain.identity.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class AppointmentRequestService {

    private final AppointmentRepository appointmentRepository;
    private final AppointmentValidationService validationService;
    private final UserAccountRepository accountRepository;
    private final AutomaticAppointmentProposalService proposals;
    private final AppointmentTriageService triage;
    private final DemoEmergencyCriteria emergencyCriteria;
    private final BookingLocks locks;

    public AppointmentRequestService(
            AppointmentRepository appointmentRepository,
            AppointmentValidationService validationService,
            UserAccountRepository accountRepository,
            AutomaticAppointmentProposalService proposals,
            AppointmentTriageService triage, DemoEmergencyCriteria emergencyCriteria, BookingLocks locks
    ) {
        this.appointmentRepository = appointmentRepository;
        this.validationService = validationService;
        this.accountRepository = accountRepository;
        this.proposals = proposals;
        this.triage = triage;
        this.emergencyCriteria = emergencyCriteria;
        this.locks = locks;
    }

    @Transactional
    public Appointment createDraft(AuthenticatedUser user) {

        ensurePatient(user);

        String appointmentId = UUID.randomUUID().toString();

        Appointment appointment = Appointment.createDraft(
                appointmentId,
                user.holderId(),
                LocalDateTime.now()
        );

        appointmentRepository.save(appointment);

        return appointment;
    }

    private void ensurePatient(AuthenticatedUser user) {

        if (user == null
                || user.holderType() != AccountHolderType.PATIENT
                || !user.hasRole(UserRole.PATIENT)) {

            throw new AppointmentAccessDeniedException(
                    "Only patients can perform this operation"
            );
        }
    }

    private Appointment findOwnedAppointment(
            AuthenticatedUser user,
            String appointmentId
    ) {
        ensurePatient(user);

        Appointment appointment = appointmentRepository
                .findById(appointmentId)
                .orElseThrow(() ->
                        new AppointmentNotFoundException(
                                "Appointment not found"
                        )
                );

        if (!appointment.getPatientId().equals(user.holderId())) {

            throw new AppointmentNotFoundException(
                    "Appointment not found"
            );
        }

        return appointment;
    }

    public Appointment getMyAppointment(
            AuthenticatedUser user,
            String appointmentId
    ) {
        return findOwnedAppointment(user, appointmentId);
    }

    Appointment findOwnedForMutation(AuthenticatedUser user, String appointmentId) {
        Appointment appointment = findOwnedAppointment(user, appointmentId);
        ensureActivePatientAccount(user);
        return appointment;
    }

    @Transactional(readOnly = true)
    public List<AppointmentSummary> listMyRequests(AuthenticatedUser user) {
        ensureActivePatientAccount(user);
        return appointmentRepository.findByPatientId(user.holderId()).stream()
                .map(AppointmentSummary::from)
                .sorted(Comparator.comparing(AppointmentSummary::updatedAt).reversed()
                        .thenComparing(AppointmentSummary::appointmentId))
                .toList();
    }

    @Transactional
    public void deleteDraft(AuthenticatedUser user, String appointmentId, LocalDateTime expectedUpdatedAt) {
        Appointment appointment = findOwnedForMutation(user, appointmentId);
        AppointmentBookingService.requireCurrent(appointment, expectedUpdatedAt);
        if (!appointment.canDeleteDraft()) {
            throw new AppointmentStatusConflictException("Only never-submitted drafts can be deleted");
        }
        appointmentRepository.deleteDraft(appointment);
    }

    @Transactional
    public Appointment updateDraft(
            AuthenticatedUser user,
            String appointmentId,
            UpdateAppointmentDraftCommand command
    ) {
        Appointment appointment =
                findOwnedAppointment(user, appointmentId);

        Objects.requireNonNull(command, "Update command is required");

        appointment.updateDraft(
                command.intake(),
                command.clinicalContext(),
                command.preferences(),
                command.resourceRequirements(),
                command.triageConsent(),
                LocalDateTime.now()
        );

        appointmentRepository.save(appointment);

        return appointment;
    }

    private String generateRequestReference() {

        return "REQ-" + UUID.randomUUID();
    }

    @Transactional
    public Appointment submitRequest(
            AuthenticatedUser user,
            String appointmentId
    ) {
        Appointment appointment =
                findOwnedAppointment(user, appointmentId);

        ensureActivePatientAccount(user);

        if (appointment.getSafetyReferral() != null) {
            return appointment;
        }
        var warning = emergencyCriteria.match(appointment.getIntake());
        if (warning.isPresent()) {
            appointment = lockAndReload(appointment);
            if (appointment.getSafetyReferral() != null) {
                return appointment;
            }
            warning = emergencyCriteria.match(appointment.getIntake());
        }

        LocalDateTime currentTime = LocalDateTime.now();

        String requestReference =
                appointment.getRequestReference();

        if (requestReference == null) {
            requestReference = generateRequestReference();
        }

        appointment.submit(requestReference, currentTime);

        ValidationResult externalResult =
                validationService.validate(
                        appointment,
                        currentTime
                );
        if (warning.isPresent()) {
            appointment.referForSafety(warning.get(), DemoEmergencyCriteria.VERSION, Instant.now(),
                    externalResult, currentTime);
            appointmentRepository.save(appointment);
            return appointment;
        }

        ValidationResult internalResult = appointment.validateRequest(currentTime);
        if (internalResult.isValid() && externalResult.isValid()) {
            appointment.markValidated(externalResult, currentTime);
            if (appointment.hasDeclinedMlTriage()) {
                appointment.referToClinicalStaff(currentTime);
            } else if (!appointment.getIntake().visitType().usesMlTriage()) {
                proposals.submitIfReady(appointment, currentTime);
            } else {
                TriageConsent consent = appointment.getTriageConsent();
                if (consent != null && consent.isComplete()) {
                    triage.startForSubmission(appointment);
                    return appointment;
                }
            }
        } else {
            appointment.markInvalid(externalResult, currentTime);
        }

        appointmentRepository.save(appointment);

        return appointment;
    }

    @Transactional
    public void recordEmergencyGuidancePresentation(AuthenticatedUser user, String appointmentId) {
        Appointment appointment = lockAndReload(findOwnedForMutation(user, appointmentId));
        if (appointment.recordEmergencyGuidancePresentation(Instant.now())) {
            appointmentRepository.save(appointment);
        }
    }

    private Appointment lockAndReload(Appointment appointment) {
        locks.acquire(appointment.getPatientId(), List.of());
        return appointmentRepository.reloadById(appointment.getAppointmentId())
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found"));
    }

    @Transactional
    public Appointment reopenDraft(
            AuthenticatedUser user,
            String appointmentId
    ) {
        Appointment appointment =
                findOwnedAppointment(user, appointmentId);

        appointment.reopenDraft(LocalDateTime.now());

        appointmentRepository.save(appointment);

        return appointment;
    }

    void ensureActivePatientAccount(AuthenticatedUser user) {
        ensurePatient(user);

        UserAccount account = accountRepository
                .findById(user.accountId())
                .orElseThrow(() ->
                        new AppointmentAccessDeniedException(
                                "Portal account not found"
                        )
                );

        if (!account.canLogin()) {
            throw new AppointmentAccessDeniedException(
                    "Portal account is not active"
            );
        }

        if (account.getHolderType() != AccountHolderType.PATIENT
                || !account.getHolderId().equals(user.holderId())
                || !account.hasRole(UserRole.PATIENT)) {
            throw new AppointmentAccessDeniedException(
                    "Portal account is not eligible for this patient"
            );
        }
    }


}
