package com.patientportal.application.triage;

import com.patientportal.application.appointment.AutomaticAppointmentProposalService;
import com.patientportal.application.appointment.CandidateRetries;
import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.triage.model.TriageAssessment;
import com.patientportal.domain.triage.model.TriageAssessmentStatus;
import com.patientportal.domain.triage.model.TriageReasonCode;
import com.patientportal.domain.triage.model.TriageResult;
import com.patientportal.domain.triage.model.UrgencyBand;
import com.patientportal.domain.triage.model.UrgencyScore;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Service
public class AppointmentTriageService {
    private final AppointmentRepository appointments;
    private final TriageAssessmentRepository assessments;
    private final TriageEngine engine;
    private final AutomaticAppointmentProposalService proposals;

    public AppointmentTriageService(
            AppointmentRepository appointments, TriageAssessmentRepository assessments, TriageEngine engine,
            AutomaticAppointmentProposalService proposals
    ) {
        this.appointments = appointments;
        this.assessments = assessments;
        this.engine = engine;
        this.proposals = proposals;
    }

    @Transactional
    public void start(String appointmentId) {
        Appointment appointment = loadAppointment(appointmentId);
        if (!assessments.findByAppointmentId(appointmentId).isEmpty()) {
            return;
        }
        startAssessment(appointment);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void startForSubmission(Appointment appointment) {
        if (!assessments.findByAppointmentId(appointment.getAppointmentId()).isEmpty()) {
            throw new AppointmentStatusConflictException("Appointment already has a triage assessment");
        }
        startAssessment(appointment);
    }

    private void startAssessment(Appointment appointment) {
        Instant startedAt = Instant.now();
        appointment.startTriage(localTime(startedAt));
        TriageAssessment assessment = TriageAssessment.start(
                UUID.randomUUID().toString(), appointment.getAppointmentId(), startedAt);
        scoreAndSave(appointment, assessment);
    }

    @Transactional
    public Appointment retry(String appointmentId) {
        Appointment appointment = loadAppointment(appointmentId);
        if (appointment.getSafetyReferral() != null) {
            throw new AppointmentStatusConflictException("Emergency safety referral blocks triage retry");
        }
        var history = assessments.findByAppointmentId(appointmentId);
        if (history.size() != 1 || history.getFirst().getStatus() != TriageAssessmentStatus.PENDING_REVIEW) {
            throw new AppointmentStatusConflictException("Retry requires exactly one pending triage assessment");
        }

        Instant retriedAt = Instant.now();
        appointment.retryTriage(localTime(retriedAt));
        scoreAndSave(appointment, history.getFirst().retry(retriedAt));
        return appointment;
    }

    private Appointment loadAppointment(String appointmentId) {
        return appointments.findById(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found"));
    }

    private void scoreAndSave(Appointment appointment, TriageAssessment assessment) {
        TriageAssessment outcome = score(appointment, assessment);
        TriageResult result = outcome.getResult().orElse(null);
        LocalDateTime outcomeTime = localTime(outcome.getAuditHistory().getLast().occurredAt());
        if (result == null) {
            appointment.markTriagePending(outcomeTime);
        } else if (result.urgencyBand() == UrgencyBand.EMERGENCY) {
            appointment.referToClinicalStaff(outcomeTime);
        } else {
            appointment.markReadyForProposal(outcomeTime);
        }

        assessments.save(outcome);
        if (appointment.getStatus() == AppointmentStatus.AWAITING_PROPOSAL) {
            proposals.submitIfReady(appointment, outcomeTime);
        }
        appointments.save(appointment);
    }

    private TriageAssessment score(Appointment appointment, TriageAssessment assessment) {
        TriageEngine.Input input = clinicalInput(appointment);
        Integer rawScore;
        try {
            rawScore = CandidateRetries.score(engine, input);
        } catch (TriageEngineUnavailableException failure) {
            return assessment.markPendingReview(TriageReasonCode.ASSESSMENT_UNAVAILABLE, Instant.now());
        }
        if (rawScore == null) {
            return assessment.markPendingReview(TriageReasonCode.ASSESSMENT_INVALID, Instant.now());
        }

        UrgencyScore urgency;
        try {
            urgency = new UrgencyScore(rawScore);
        } catch (IllegalArgumentException invalidScore) {
            return assessment.markPendingReview(TriageReasonCode.ASSESSMENT_INVALID, Instant.now());
        }
        return assessment.complete(new TriageResult(urgency), Instant.now());
    }

    private static TriageEngine.Input clinicalInput(Appointment appointment) {
        var intake = appointment.getIntake();
        var context = appointment.getClinicalContext();
        if (context == null) {
            return new TriageEngine.Input(intake.visitType(), intake.reasonForVisit(), intake.symptoms(),
                    intake.symptomDuration(), null, null, null, null, null, null);
        }
        return new TriageEngine.Input(intake.visitType(), intake.reasonForVisit(), intake.symptoms(),
                intake.symptomDuration(), context.age(), context.pregnant(), context.chronicConditions(),
                context.takingMedication(), context.currentMedications(), context.allergies());
    }

    private static LocalDateTime localTime(Instant time) {
        return LocalDateTime.ofInstant(time, ZoneId.systemDefault());
    }
}
