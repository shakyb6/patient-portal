package com.patientportal.domain.appointment.model;

import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.domain.appointment.exception.TriageInputValidationException;
import com.patientportal.domain.appointment.validation.AppointmentValidator;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Appointment {

    private final String appointmentId;
    private final String patientId;

    private String requestReference;
    private String appointmentNumber;

    private AppointmentStatus status;

    private AppointmentIntake intake;
    private ClinicalContext clinicalContext;
    private AppointmentPreferences preferences;
    private ResourceRequirements resourceRequirements;
    private TriageConsent triageConsent;

    private AppointmentProposal proposal;

    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime submittedAt;
    private LocalDateTime confirmedAt;

    private List<ValidationError> validationErrors = List.of();

    private String reservationId;

    private String cancellationReason;
    private LocalDateTime cancelledAt;

    private String replacementAppointmentId;
    private LocalDateTime rescheduledAt;

    private LocalDateTime completedAt;
    private LocalDateTime noShowMarkedAt;
    private SafetyReferral safetyReferral;

    private Appointment(
            String appointmentId,
            String patientId,
            LocalDateTime currentTime
    ) {

        if (appointmentId == null || appointmentId.isBlank()) {
            throw new IllegalArgumentException(
                    "Appointment ID is required"
            );
        }

        if (patientId == null || patientId.isBlank()) {
            throw new IllegalArgumentException(
                    "Patient ID is required"
            );
        }

        if (currentTime == null) {
            throw new IllegalArgumentException(
                    "Creation time is required"
            );
        }

        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.status = AppointmentStatus.DRAFT;
        this.createdAt = currentTime;
        this.updatedAt = currentTime;
    }

    public static Appointment createDraft(
            String appointmentId,
            String patientId,
            LocalDateTime currentTime
    ) {
        return new Appointment(
                appointmentId,
                patientId,
                currentTime
        );
    }

    public static Appointment restore(AppointmentState state) {
        Appointment appointment = new Appointment(
                state.appointmentId(), state.patientId(), state.createdAt());
        appointment.requestReference = state.requestReference();
        appointment.appointmentNumber = state.appointmentNumber();
        appointment.status = state.status();
        appointment.intake = state.intake();
        appointment.clinicalContext = state.clinicalContext();
        appointment.preferences = state.preferences();
        appointment.resourceRequirements = state.resourceRequirements();
        appointment.triageConsent = state.triageConsent();
        appointment.proposal = state.proposal();
        appointment.updatedAt = state.updatedAt();
        appointment.submittedAt = state.submittedAt();
        appointment.confirmedAt = state.confirmedAt();
        appointment.validationErrors = state.validationErrors();
        appointment.reservationId = state.reservationId();
        appointment.cancellationReason = state.cancellationReason();
        appointment.cancelledAt = state.cancelledAt();
        appointment.replacementAppointmentId = state.replacementAppointmentId();
        appointment.rescheduledAt = state.rescheduledAt();
        appointment.completedAt = state.completedAt();
        appointment.noShowMarkedAt = state.noShowMarkedAt();
        appointment.safetyReferral = state.safetyReferral();
        return appointment;
    }

    public AppointmentState snapshot() {
        return new AppointmentState(
                appointmentId, patientId, requestReference, appointmentNumber,
                status, intake, clinicalContext, preferences, resourceRequirements,
                triageConsent, proposal, createdAt, updatedAt, submittedAt,
                confirmedAt, validationErrors, reservationId, cancellationReason,
                cancelledAt, replacementAppointmentId, rescheduledAt, completedAt,
                noShowMarkedAt, safetyReferral);
    }

    public void updateDraft(
            AppointmentIntake intake,
            ClinicalContext clinicalContext,
            AppointmentPreferences preferences,
            ResourceRequirements resourceRequirements,
            TriageConsent triageConsent,
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.DRAFT);

        ensureValidUpdateTime(currentTime);

        this.intake = intake;
        this.clinicalContext = clinicalContext;
        this.preferences = preferences;
        this.resourceRequirements = resourceRequirements;
        this.triageConsent = triageConsent;
        this.updatedAt = currentTime;
    }

    private void ensureStatus(AppointmentStatus expectedStatus) {

        if (this.status != expectedStatus) {
            throw new AppointmentStatusConflictException(expectedStatus, status);
        }
    }

    public void submit(
            String requestReference,
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.DRAFT);
        ensureValidUpdateTime(currentTime);

        if (requestReference == null
                || requestReference.isBlank()) {

            throw new IllegalArgumentException(
                    "Request reference is required"
            );
        }

        if (this.requestReference != null
                && !this.requestReference.equals(requestReference)) {

            throw new IllegalArgumentException(
                    "Existing request reference cannot be changed"
            );
        }

        this.requestReference = requestReference;
        this.submittedAt = currentTime;
        this.updatedAt = currentTime;
        this.validationErrors = List.of();
        this.status = AppointmentStatus.SUBMITTED;
    }

    private void ensureValidUpdateTime(
            LocalDateTime currentTime
    ) {

        if (currentTime == null
                || currentTime.isBefore(updatedAt)) {

            throw new IllegalArgumentException(
                    "Invalid update time"
            );
        }
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getRequestReference() {
        return requestReference;
    }

    public String getAppointmentNumber() {
        return appointmentNumber;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public AppointmentIntake getIntake() {
        return intake;
    }

    public ClinicalContext getClinicalContext() {
        return clinicalContext;
    }

    public AppointmentPreferences getPreferences() {
        return preferences;
    }

    public ResourceRequirements getResourceRequirements() {
        return resourceRequirements;
    }

    public TriageConsent getTriageConsent() {
        return triageConsent;
    }

    public AppointmentProposal getProposal() {
        return proposal;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public List<ValidationError> getValidationErrors() {
        return validationErrors;
    }

    public String getReservationId() {
        return reservationId;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public String getReplacementAppointmentId() {
        return replacementAppointmentId;
    }

    public LocalDateTime getRescheduledAt() {
        return rescheduledAt;
    }

    public LocalDateTime getNoShowMarkedAt() {
        return noShowMarkedAt;
    }

    public SafetyReferral getSafetyReferral() {
        return safetyReferral;
    }

    public void referForSafety(String criterionId, String criterionVersion, Instant decisionTime,
                               ValidationResult externalResult, LocalDateTime currentTime) {
        ensureStatus(AppointmentStatus.SUBMITTED);
        var errors = new ArrayList<>(validateRequest(currentTime).errors());
        errors.addAll(externalResult.errors());
        var referral = new SafetyReferral(criterionId, criterionVersion, decisionTime, decisionTime, null);
        markReferred(currentTime);
        validationErrors = List.copyOf(errors);
        safetyReferral = referral;
    }

    public boolean recordEmergencyGuidancePresentation(Instant presentedAt) {
        if (safetyReferral == null) {
            throw new AppointmentStatusConflictException("Appointment has no emergency safety referral");
        }
        if (safetyReferral.guidancePresentedAt() != null) {
            return false;
        }
        safetyReferral = safetyReferral.recordPresentation(presentedAt);
        return true;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public ValidationResult validateRequest(
            LocalDateTime currentTime
    ) {
        ensureStatus(AppointmentStatus.SUBMITTED);
        ensureValidUpdateTime(currentTime);

        return AppointmentValidator.validate(this, currentTime);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public void markValidated(
            ValidationResult externalResult,
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.SUBMITTED);
        ensureValidUpdateTime(currentTime);

        if (externalResult == null) {
            throw new IllegalArgumentException(
                    "External validation result is required"
            );
        }

        ValidationResult internalResult =
                validateRequest(currentTime);

        if (!internalResult.isValid()
                || !externalResult.isValid()) {

            throw new IllegalStateException(
                    "Appointment has unresolved validation errors"
            );
        }

        this.validationErrors = List.of();
        this.status = AppointmentStatus.VALIDATED;
        this.updatedAt = currentTime;
    }

    public void markInvalid(
            ValidationResult externalResult,
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.SUBMITTED);
        ensureValidUpdateTime(currentTime);

        if (externalResult == null) {
            throw new IllegalArgumentException(
                    "External validation result is required"
            );
        }

        List<ValidationError> errors = new ArrayList<>();

        errors.addAll(
                validateRequest(currentTime).errors()
        );

        errors.addAll(externalResult.errors());

        if (errors.isEmpty()) {
            throw new IllegalArgumentException(
                    "Validation errors are required"
            );
        }

        this.validationErrors = List.copyOf(errors);
        this.status = AppointmentStatus.INVALID;
        this.updatedAt = currentTime;
    }

    public void reopenDraft(LocalDateTime currentTime) {

        ensureStatus(AppointmentStatus.INVALID);
        ensureValidUpdateTime(currentTime);

        this.status = AppointmentStatus.DRAFT;
        this.validationErrors = List.of();
        this.updatedAt = currentTime;
    }

    public void startTriage(LocalDateTime currentTime) {

        ensureStatus(AppointmentStatus.VALIDATED);
        ensureMlTriageEligible();
        ensureValidUpdateTime(currentTime);
        ensureValidTriageInput();

        this.status = AppointmentStatus.UNDER_TRIAGE;
        this.updatedAt = currentTime;
    }

    public void markTriagePending(
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.UNDER_TRIAGE);
        ensureValidUpdateTime(currentTime);

        this.status = AppointmentStatus.TRIAGE_PENDING;
        this.updatedAt = currentTime;
    }

    public void retryTriage(LocalDateTime currentTime) {

        ensureStatus(AppointmentStatus.TRIAGE_PENDING);
        ensureMlTriageEligible();
        ensureValidUpdateTime(currentTime);
        ensureValidTriageInput();

        this.status = AppointmentStatus.UNDER_TRIAGE;
        this.updatedAt = currentTime;
    }

    private void ensureValidTriageInput() {
        ValidationResult result = AppointmentValidator.validateClinicalInput(this);
        if (!result.isValid()) {
            throw new TriageInputValidationException(result.errors());
        }
    }

    public void referToClinicalStaff(
            LocalDateTime currentTime
    ) {

        if (status != AppointmentStatus.VALIDATED || !hasDeclinedMlTriage()) {
            ensureStatus(AppointmentStatus.UNDER_TRIAGE);
        }
        markReferred(currentTime);
    }

    public void referWhenUrgentSlotUnavailable(LocalDateTime currentTime) {
        ensureStatus(AppointmentStatus.AWAITING_PROPOSAL);
        ensureMlTriageEligible();
        markReferred(currentTime);
    }

    private void markReferred(LocalDateTime currentTime) {
        ensureValidUpdateTime(currentTime);

        this.status =
                AppointmentStatus.REFERRED_TO_CLINICAL_STAFF;

        this.updatedAt = currentTime;
    }

    public void markReadyForProposal(
            LocalDateTime currentTime
    ) {

        VisitType visitType = visitType();
        if (status != AppointmentStatus.VALIDATED || visitType == null || visitType.usesMlTriage()) {
            ensureStatus(AppointmentStatus.UNDER_TRIAGE);
        }
        ensureValidUpdateTime(currentTime);

        this.status = AppointmentStatus.AWAITING_PROPOSAL;
        this.updatedAt = currentTime;
    }

    public boolean hasDeclinedMlTriage() {
        VisitType visitType = visitType();
        return visitType != null && visitType.usesMlTriage()
                && triageConsent != null && Boolean.FALSE.equals(triageConsent.automatedTriageAccepted());
    }

    private VisitType visitType() {
        return intake == null ? null : intake.visitType();
    }

    private void ensureMlTriageEligible() {
        VisitType visitType = visitType();
        if (visitType == null || !visitType.usesMlTriage()
                || triageConsent == null || !triageConsent.isComplete()) {
            throw new AppointmentStatusConflictException(
                    "ML triage requires an eligible visit type and affirmative consent");
        }
    }

    public void proposeAppointment(
            AppointmentProposal proposal,
            LocalDateTime currentTime
    ) {
        proposeAppointment(proposal, resourceRequirements, currentTime);
    }

    public void proposeAppointment(
            AppointmentProposal proposal,
            ResourceRequirements requiredResources,
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.AWAITING_PROPOSAL);
        ensureValidUpdateTime(currentTime);

        if (proposal == null) {
            throw new IllegalArgumentException(
                    "Appointment proposal is required"
            );
        }

        if (!proposal.timeSlot().isFuture(currentTime)) {
            throw new IllegalArgumentException(
                    "Proposed appointment must be in the future"
            );
        }

        if (!proposal.satisfies(requiredResources)) {
            throw new IllegalArgumentException(
                    "Proposal does not satisfy resource requirements"
            );
        }

        this.proposal = proposal;
        this.status = AppointmentStatus.AWAITING_PATIENT_RESPONSE;
        this.updatedAt = currentTime;
    }

    public void acceptProposal(
            LocalDateTime currentTime
    ) {

        ensureStatus(
                AppointmentStatus.AWAITING_PATIENT_RESPONSE
        );

        ensureValidUpdateTime(currentTime);

        if (proposal == null) {
            throw new IllegalStateException(
                    "No appointment proposal exists"
            );
        }

        if (!proposal.timeSlot().isFuture(currentTime)) {
            throw new IllegalStateException(
                    "The proposed appointment time has expired"
            );
        }

        this.status = AppointmentStatus.PROPOSAL_ACCEPTED;
        this.updatedAt = currentTime;
    }

    public void rejectProposal(
            LocalDateTime currentTime
    ) {

        ensureStatus(
                AppointmentStatus.AWAITING_PATIENT_RESPONSE
        );

        ensureValidUpdateTime(currentTime);

        this.status = AppointmentStatus.PROPOSAL_REJECTED;
        this.updatedAt = currentTime;
    }

    public void requestAnotherProposal(
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.PROPOSAL_REJECTED);
        ensureValidUpdateTime(currentTime);

        this.proposal = null;
        this.status = AppointmentStatus.AWAITING_PROPOSAL;
        this.updatedAt = currentTime;
    }

    public void confirm(
            String appointmentNumber,
            String reservationId,
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.PROPOSAL_ACCEPTED);
        ensureValidUpdateTime(currentTime);

        if (isBlank(appointmentNumber)) {
            throw new IllegalArgumentException(
                    "Appointment number is required"
            );
        }

        if (isBlank(reservationId)) {
            throw new IllegalArgumentException(
                    "Reservation ID is required"
            );
        }

        if (proposal == null) {
            throw new IllegalStateException(
                    "Appointment proposal is required"
            );
        }

        if (!proposal.timeSlot().isFuture(currentTime)) {
            throw new IllegalStateException(
                    "Proposed appointment time has expired"
            );
        }

        this.appointmentNumber = appointmentNumber;
        this.reservationId = reservationId;
        this.confirmedAt = currentTime;
        this.updatedAt = currentTime;
        this.status = AppointmentStatus.CONFIRMED;
    }

    public void reservationFailed(
            LocalDateTime currentTime
    ) {

        ensureStatus(AppointmentStatus.PROPOSAL_ACCEPTED);
        ensureValidUpdateTime(currentTime);

        this.proposal = null;
        this.status = AppointmentStatus.AWAITING_PROPOSAL;
        this.updatedAt = currentTime;
    }

    public void withdrawHeldProposal(LocalDateTime now) {
        ensureStatus(AppointmentStatus.AWAITING_PATIENT_RESPONSE);
        ensureValidUpdateTime(now);
        if (proposal == null || proposal.holdId() == null) {
            throw new AppointmentStatusConflictException("No held proposal exists");
        }
        proposal = null;
        status = AppointmentStatus.AWAITING_PROPOSAL;
        updatedAt = now;
    }

    public boolean canModify(
            LocalDateTime currentTime,
            Duration cutoff
    ) {

        if (currentTime == null
                || cutoff == null
                || cutoff.isNegative()) {

            throw new IllegalArgumentException(
                    "Invalid modification time or cutoff"
            );
        }

        if (status != AppointmentStatus.CONFIRMED
                || proposal == null) {

            return false;
        }

        LocalDateTime startTime =
                proposal.timeSlot().startTime();

        if (!startTime.isAfter(currentTime)) {
            return false;
        }

        LocalDateTime modificationDeadline =
                startTime.minus(cutoff);

        return !currentTime.isAfter(modificationDeadline);
    }

    public void cancel(
            String reason,
            LocalDateTime currentTime,
            Duration cutoff
    ) {

        ensureStatus(AppointmentStatus.CONFIRMED);
        ensureValidUpdateTime(currentTime);

        if (!canModify(currentTime, cutoff)) {
            throw new IllegalStateException(
                    "Appointment cancellation deadline has passed"
            );
        }

        if (isBlank(reason)) {
            throw new IllegalArgumentException(
                    "Cancellation reason is required"
            );
        }

        this.cancellationReason = reason;
        this.cancelledAt = currentTime;
        this.status = AppointmentStatus.CANCELLED;
        this.updatedAt = currentTime;
    }

    public void markRescheduled(
            String replacementAppointmentId,
            LocalDateTime currentTime,
            Duration cutoff
    ) {

        ensureStatus(AppointmentStatus.CONFIRMED);
        ensureValidUpdateTime(currentTime);

        if (!canModify(currentTime, cutoff)) {
            throw new IllegalStateException(
                    "Appointment rescheduling deadline has passed"
            );
        }

        if (isBlank(replacementAppointmentId)) {
            throw new IllegalArgumentException(
                    "Replacement appointment ID is required"
            );
        }

        if (this.appointmentId.equals(
                replacementAppointmentId)) {

            throw new IllegalArgumentException(
                    "Replacement appointment cannot be the same appointment"
            );
        }

        this.replacementAppointmentId =
                replacementAppointmentId;

        this.rescheduledAt = currentTime;
        this.status = AppointmentStatus.RESCHEDULED;
        this.updatedAt = currentTime;
    }

    public void complete(LocalDateTime currentTime) {

        ensureStatus(AppointmentStatus.CONFIRMED);
        ensureValidUpdateTime(currentTime);

        if (proposal == null) {
            throw new IllegalStateException(
                    "Appointment proposal is required"
            );
        }

        if (currentTime.isBefore(
                proposal.timeSlot().startTime())) {

            throw new IllegalStateException(
                    "Appointment has not started yet"
            );
        }

        this.completedAt = currentTime;
        this.status = AppointmentStatus.COMPLETED;
        this.updatedAt = currentTime;
    }

    public void markNoShow(LocalDateTime currentTime) {

        ensureStatus(AppointmentStatus.CONFIRMED);
        ensureValidUpdateTime(currentTime);

        if (proposal == null) {
            throw new IllegalStateException(
                    "Appointment proposal is required"
            );
        }

        if (currentTime.isBefore(
                proposal.timeSlot().endTime())) {

            throw new IllegalStateException(
                    "Appointment time has not ended yet"
            );
        }

        this.noShowMarkedAt = currentTime;
        this.status = AppointmentStatus.NO_SHOW;
        this.updatedAt = currentTime;
    }

    public boolean canDeleteDraft() {
        return canDeleteDraft(status, submittedAt, requestReference);
    }

    public static boolean canDeleteDraft(AppointmentStatus status, LocalDateTime submittedAt, String requestReference) {
        return status == AppointmentStatus.DRAFT && submittedAt == null && requestReference == null;
    }

    public boolean isTerminal() {
        return status.isTerminal();
    }



}
