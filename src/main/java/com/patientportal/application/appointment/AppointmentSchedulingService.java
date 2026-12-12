package com.patientportal.application.appointment;

import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.triage.model.TriageAssessmentStatus;
import com.patientportal.domain.triage.model.UrgencyBand;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AppointmentSchedulingService {
    private final AppointmentRepository appointments;
    private final TriageAssessmentRepository assessments;
    private final SlotGenerationService slots;

    public AppointmentSchedulingService(
            AppointmentRepository appointments, TriageAssessmentRepository assessments, SlotGenerationService slots
    ) {
        this.appointments = appointments;
        this.assessments = assessments;
        this.slots = slots;
    }

    @Transactional
    public List<AppointmentProposal> findCandidates(
            String appointmentId, LocalDateTime now, LocalDate from, LocalDate through, int maxResults
    ) {
        if (appointmentId == null || appointmentId.isBlank() || now == null || from == null || through == null) {
            throw new IllegalArgumentException("Appointment ID, current time, and search dates are required");
        }
        if (through.isBefore(from) || maxResults <= 0) {
            throw new IllegalArgumentException("Search dates must be in order and result limit must be positive");
        }

        Appointment appointment = appointments.findById(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found"));
        AppointmentStatus previousStatus = appointment.getStatus();
        List<AppointmentProposal> candidates = findCandidates(appointment, now, from, through, maxResults);
        if (previousStatus != AppointmentStatus.REFERRED_TO_CLINICAL_STAFF
                && appointment.getStatus() == AppointmentStatus.REFERRED_TO_CLINICAL_STAFF) {
            appointments.save(appointment);
        }
        return candidates;
    }

    List<AppointmentProposal> findCandidates(
            Appointment appointment, LocalDateTime now, LocalDate from, LocalDate through, int maxResults
    ) {
        return findCandidates(appointment, now, from, through, maxResults, null);
    }

    List<AppointmentProposal> findCandidates(
            Appointment appointment, LocalDateTime now, LocalDate from, LocalDate through, int maxResults, TimeSlot excluded
    ) {
        return findCandidates(appointment, now, from, through, maxResults, excluded, List.of());
    }

    List<AppointmentProposal> findCandidates(
            Appointment appointment, LocalDateTime now, LocalDate from, LocalDate through,
            int maxResults, TimeSlot excluded, List<TimeSlot> heldSlots
    ) {
        String appointmentId = appointment.getAppointmentId();
        AppointmentStatus status = appointment.getStatus();
        if (status == AppointmentStatus.REFERRED_TO_CLINICAL_STAFF) {
            return List.of();
        }
        VisitType visitType = appointment.getIntake() == null ? null : appointment.getIntake().visitType();
        if (visitType == null || (status != AppointmentStatus.AWAITING_PROPOSAL
                && (status != AppointmentStatus.VALIDATED || visitType.usesMlTriage()))) {
            throw new AppointmentStatusConflictException("Appointment is not ready for scheduling");
        }
        if (!visitType.usesMlTriage()) {
            return generate(appointment, visitType, now, from, through, maxResults, excluded, heldSlots, false);
        }
        if (appointment.getTriageConsent() == null || !appointment.getTriageConsent().isComplete()) {
            throw new AppointmentStatusConflictException("Scheduling a triaged visit requires affirmative consent");
        }

        return switch (completedUrgency(appointmentId)) {
            case ROUTINE -> generate(appointment, visitType, now, from, through, maxResults, excluded, heldSlots, false);
            case SOON -> generate(appointment, visitType, now, from, through, maxResults, excluded, heldSlots, true);
            case URGENT -> sameDayOrRefer(appointment, visitType, now, maxResults, excluded, heldSlots);
            case EMERGENCY -> List.of();
        };
    }

    private UrgencyBand completedUrgency(String appointmentId) {
        var history = assessments.findByAppointmentId(appointmentId);
        if (history.size() != 1 || history.getFirst().getStatus() != TriageAssessmentStatus.COMPLETED) {
            throw new AppointmentStatusConflictException("Scheduling requires exactly one completed triage assessment");
        }
        return history.getFirst().getResult().orElseThrow().urgencyBand();
    }

    private List<AppointmentProposal> sameDayOrRefer(
            Appointment appointment, VisitType visitType, LocalDateTime now, int maxResults,
            TimeSlot excluded, List<TimeSlot> heldSlots
    ) {
        LocalDate today = now.toLocalDate();
        List<AppointmentProposal> candidates =
                generate(appointment, visitType, now, today, today, maxResults, excluded, heldSlots, false);
        if (candidates.isEmpty()) {
            appointment.referWhenUrgentSlotUnavailable(now);
        }
        return candidates;
    }

    private List<AppointmentProposal> generate(
            Appointment appointment, VisitType visitType, LocalDateTime now,
            LocalDate from, LocalDate through, int maxResults, TimeSlot excluded, List<TimeSlot> heldSlots,
            boolean earliest
    ) {
        if (!heldSlots.isEmpty()) {
            return slots.generateAvoidingHolds(visitType, appointment.getPreferences(), now, from, through,
                    maxResults, excluded, heldSlots, earliest);
        }
        if (earliest) {
            return excluded == null
                    ? slots.generateEarliest(visitType, appointment.getPreferences(), now, from, through, maxResults)
                    : slots.generateEarliest(visitType, appointment.getPreferences(), now, from, through, maxResults, excluded);
        }
        return excluded == null
                ? slots.generate(visitType, appointment.getPreferences(), now, from, through, maxResults)
                : slots.generate(visitType, appointment.getPreferences(), now, from, through, maxResults, excluded);
    }
}
