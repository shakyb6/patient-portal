package com.patientportal.application.appointment;

import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.policy.VisitSchedulingPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AutomaticAppointmentProposalService {
    private final AppointmentSchedulingService scheduling;
    private final VisitSchedulingPolicy visitPolicy;
    private final ClinicSchedulingPolicy clinicPolicy;

    public AutomaticAppointmentProposalService(
            AppointmentSchedulingService scheduling, VisitSchedulingPolicy visitPolicy, ClinicSchedulingPolicy clinicPolicy
    ) {
        this.scheduling = scheduling;
        this.visitPolicy = visitPolicy;
        this.clinicPolicy = clinicPolicy;
    }

    // The triggering use case persists this appointment in the same transaction.
    @Transactional(propagation = Propagation.MANDATORY)
    public void submitIfReady(Appointment appointment, LocalDateTime now) {
        submitIfReady(appointment, now, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void submitIfReady(Appointment appointment, LocalDateTime now, TimeSlot excluded) {
        VisitType visitType = appointment.getIntake() == null ? null : appointment.getIntake().visitType();
        AppointmentStatus status = appointment.getStatus();
        if (visitType == null || (status != AppointmentStatus.AWAITING_PROPOSAL
                && (status != AppointmentStatus.VALIDATED || visitType.usesMlTriage()))) {
            return;
        }

        LocalDate today = now.toLocalDate();
        LocalDate through = today.plusDays(clinicPolicy.getMaxBookingDays());
        List<AppointmentProposal> candidates = excluded == null
                ? scheduling.findCandidates(appointment, now, today, through, 1)
                : scheduling.findCandidates(appointment, now, today, through, 1, excluded);
        if (candidates.isEmpty()) {
            return;
        }

        AppointmentProposal proposal = candidates.getFirst();
        VisitSchedulingPolicy.Rule rule = visitPolicy.forVisitType(visitType);
        if (!proposal.timeSlot().duration().equals(rule.duration())) {
            throw new IllegalStateException("Generated proposal duration does not match the visit type");
        }
        if (status == AppointmentStatus.VALIDATED) {
            appointment.markReadyForProposal(now);
        }
        appointment.proposeAppointment(proposal, rule.resourceRequirements(), now);
    }
}
