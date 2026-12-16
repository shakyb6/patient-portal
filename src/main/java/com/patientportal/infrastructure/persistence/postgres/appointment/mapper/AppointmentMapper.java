package com.patientportal.infrastructure.persistence.postgres.appointment.mapper;

import com.patientportal.domain.appointment.model.*;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaValues;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.SafetyReferralEmbeddable;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;

import static com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaValues.*;

@Component
public class AppointmentMapper {
    public AppointmentSummary toSummary(AppointmentJpaEntity entity) {
        var intake = entity.getIntake();
        return new AppointmentSummary(entity.getAppointmentId(), entity.getPatientId(), entity.getRequestReference(),
                entity.getAppointmentNumber(), intake == null ? null : intake.visitType(), entity.getStatus(),
                toLocalDateTime(entity.getCreatedAt()), toLocalDateTime(entity.getUpdatedAt()),
                toLocalDateTime(entity.getSubmittedAt()), toLocalDateTime(entity.getConfirmedAt()),
                toProposal(entity.getProposal()));
    }

    public Appointment toDomain(AppointmentJpaEntity entity) {
        return Appointment.restore(new AppointmentState(
                entity.getAppointmentId(),
                entity.getPatientId(),
                entity.getRequestReference(),
                entity.getAppointmentNumber(),
                entity.getStatus(),
                toIntake(entity.getIntake()),
                toClinicalContext(entity),
                toPreferences(entity.getPreferences()),
                entity.getResourceRequirements() == null ? null : new ResourceRequirements(
                        entity.getResourceRequirements().resourcesSpecified() ? entity.getRequiredResources() : null),
                toConsent(entity.getTriageConsent()),
                toProposal(entity.getProposal()),
                toLocalDateTime(entity.getCreatedAt()),
                toLocalDateTime(entity.getUpdatedAt()),
                toLocalDateTime(entity.getSubmittedAt()),
                toLocalDateTime(entity.getConfirmedAt()),
                entity.getValidationErrors().stream()
                        .map(error -> new ValidationError(error.field(), error.message()))
                        .toList(),
                entity.getReservationId(),
                entity.getCancellationReason(),
                toLocalDateTime(entity.getCancelledAt()),
                entity.getReplacementAppointmentId(),
                toLocalDateTime(entity.getRescheduledAt()),
                toLocalDateTime(entity.getCompletedAt()),
                toLocalDateTime(entity.getNoShowMarkedAt()), toSafetyReferral(entity.getSafetyReferral())));
    }

    public void updateEntity(AppointmentState state, AppointmentJpaEntity entity) {
        entity.setRequestReference(state.requestReference());
        entity.setAppointmentNumber(state.appointmentNumber());
        entity.setStatus(state.status());
        entity.setIntake(fromIntake(state.intake()));
        updateClinicalContext(state.clinicalContext(), entity);
        entity.setPreferences(fromPreferences(state.preferences()));
        ResourceRequirements requirements = state.resourceRequirements();
        entity.setResourceRequirements(requirements == null ? null
                : new Resources(requirements.requiredResources() != null));
        replaceContents(entity.getRequiredResources(), requirements == null ? null : requirements.requiredResources());
        entity.setTriageConsent(fromConsent(state.triageConsent()));
        entity.setProposal(fromProposal(state.proposal()));
        entity.setCreatedAt(PreciseTimestamp.from(state.createdAt()));
        entity.setUpdatedAt(PreciseTimestamp.from(state.updatedAt()));
        entity.setSubmittedAt(PreciseTimestamp.from(state.submittedAt()));
        entity.setConfirmedAt(PreciseTimestamp.from(state.confirmedAt()));
        replaceContents(entity.getValidationErrors(), state.validationErrors().stream()
                .map(error -> new AppointmentJpaValues.Error(true, error.field(), error.message()))
                .toList());
        entity.setReservationId(state.reservationId());
        entity.setCancellationReason(state.cancellationReason());
        entity.setCancelledAt(PreciseTimestamp.from(state.cancelledAt()));
        entity.setReplacementAppointmentId(state.replacementAppointmentId());
        entity.setRescheduledAt(PreciseTimestamp.from(state.rescheduledAt()));
        entity.setCompletedAt(PreciseTimestamp.from(state.completedAt()));
        entity.setNoShowMarkedAt(PreciseTimestamp.from(state.noShowMarkedAt()));
        var referral = state.safetyReferral();
        entity.setSafetyReferral(referral == null ? null : new SafetyReferralEmbeddable(
                SafetyReferral.DECISION, SafetyReferral.REASON, referral.criterionId(), referral.criterionVersion(),
                referral.decidedAt(), referral.referredAt(), referral.guidancePresentedAt()));
    }

    private static SafetyReferral toSafetyReferral(SafetyReferralEmbeddable stored) {
        if (stored == null) {
            return null;
        }
        if (!SafetyReferral.DECISION.equals(stored.decision()) || !SafetyReferral.REASON.equals(stored.reasonCode())) {
            throw new IllegalStateException("Unknown emergency safety referral decision");
        }
        return new SafetyReferral(stored.criterionId(), stored.criterionVersion(), stored.decidedAt(),
                stored.referredAt(), stored.guidancePresentedAt());
    }

    private static Intake fromIntake(AppointmentIntake intake) {
        return intake == null ? null : new Intake(
                true, intake.visitType(), intake.reasonForVisit(), intake.symptoms(), intake.symptomDuration());
    }

    private static AppointmentIntake toIntake(Intake intake) {
        return intake == null ? null : new AppointmentIntake(
                intake.visitType(), intake.reasonForVisit(), intake.symptoms(), intake.symptomDuration());
    }

    private static void updateClinicalContext(ClinicalContext clinical, AppointmentJpaEntity entity) {
        if (clinical == null) {
            entity.setClinicalContext(null);
            replaceContents(entity.getChronicConditions(), null);
            replaceContents(entity.getCurrentMedications(), null);
            replaceContents(entity.getAllergies(), null);
            return;
        }
        entity.setClinicalContext(new Clinical(
                clinical.age(), clinical.pregnant(), clinical.takingMedication(),
                clinical.chronicConditions() != null, clinical.currentMedications() != null,
                clinical.allergies() != null));
        replaceContents(entity.getChronicConditions(), clinical.chronicConditions());
        replaceContents(entity.getCurrentMedications(), clinical.currentMedications());
        replaceContents(entity.getAllergies(), clinical.allergies());
    }

    private static ClinicalContext toClinicalContext(AppointmentJpaEntity entity) {
        Clinical clinical = entity.getClinicalContext();
        return clinical == null ? null : new ClinicalContext(
                clinical.age(), clinical.pregnant(),
                clinical.chronicConditionsSpecified() ? entity.getChronicConditions() : null,
                clinical.takingMedication(),
                clinical.currentMedicationsSpecified() ? entity.getCurrentMedications() : null,
                clinical.allergiesSpecified() ? entity.getAllergies() : null);
    }

    private static Preferences fromPreferences(AppointmentPreferences preferences) {
        return preferences == null ? null : new Preferences(
                true, preferences.preferredDoctorId(), preferences.preferredFacilityId(),
                preferences.preferredDate(), toNanoOfDay(preferences.preferredStartTime()),
                toNanoOfDay(preferences.preferredEndTime()));
    }

    private static AppointmentPreferences toPreferences(Preferences preferences) {
        return preferences == null ? null : new AppointmentPreferences(
                preferences.preferredDoctorId(), preferences.preferredFacilityId(), preferences.preferredDate(),
                toLocalTime(preferences.preferredStartNanoOfDay()), toLocalTime(preferences.preferredEndNanoOfDay()));
    }

    private static Consent fromConsent(TriageConsent consent) {
        return consent == null ? null : new Consent(
                true, consent.automatedTriageAccepted(), consent.informationConfirmed());
    }

    private static TriageConsent toConsent(Consent consent) {
        return consent == null ? null : new TriageConsent(
                consent.automatedTriageAccepted(), consent.informationConfirmed());
    }

    private static Proposal fromProposal(AppointmentProposal proposal) {
        return proposal == null ? null : new Proposal(
                PreciseTimestamp.from(proposal.timeSlot().startTime()),
                PreciseTimestamp.from(proposal.timeSlot().endTime()),
                proposal.doctorId(), proposal.nurseId(), proposal.roomId(), proposal.facilityId(),
                proposal.holdId(), proposal.holdExpiresAt());
    }

    private static AppointmentProposal toProposal(Proposal proposal) {
        return proposal == null ? null : new AppointmentProposal(
                new TimeSlot(proposal.start().toLocalDateTime(), proposal.end().toLocalDateTime()),
                proposal.doctorId(), proposal.nurseId(), proposal.roomId(), proposal.facilityId(),
                proposal.holdId(), proposal.holdExpiresAt());
    }

    private static LocalDateTime toLocalDateTime(PreciseTimestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private static Long toNanoOfDay(LocalTime time) {
        return time == null ? null : time.toNanoOfDay();
    }

    private static LocalTime toLocalTime(Long nanoOfDay) {
        return nanoOfDay == null ? null : LocalTime.ofNanoOfDay(nanoOfDay);
    }

    private static <T> void replaceContents(Collection<T> stored, Collection<T> values) {
        if (stored.equals(values)) {
            return;
        }
        stored.clear();
        if (values != null) {
            stored.addAll(values);
        }
    }
}
