package com.patientportal.application.appointment;

import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.policy.VisitSchedulingPolicy;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.service.AppointmentValidationService;
import com.patientportal.domain.reservation.model.ResourceReservation;
import com.patientportal.domain.reservation.model.ResourceReservationStatus;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.service.ResourceAvailabilityService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.patientportal.application.appointment.AppointmentBookingService.resourceIds;
import static com.patientportal.application.appointment.AppointmentBookingService.resourceReferences;

@Service
public class ProposalHolds {
    private final AppointmentRepository appointments;
    private final ResourceReservationRepository reservations;
    private final BookingLocks locks;
    private final AppointmentValidationService validation;
    private final ResourceAvailabilityService availability;
    private final VisitSchedulingPolicy policy;
    private final RoomRepository rooms;
    private final Clock clock;
    private final Duration duration;
    private final boolean enabled;

    public ProposalHolds(AppointmentRepository appointments, ResourceReservationRepository reservations, BookingLocks locks,
                         AppointmentValidationService validation, ResourceAvailabilityService availability, VisitSchedulingPolicy policy,
                         RoomRepository rooms, Clock clock,
                         @Value("${portal.appointments.hold-duration:PT30M}") String configuredDuration,
                         @Value("${portal.appointments.holds-enabled:true}") boolean enabled) {
        Duration duration = Duration.parse(configuredDuration);
        if (duration.isNegative() || duration.isZero()) {
            throw new IllegalArgumentException("Proposal hold duration must be positive");
        }
        this.appointments = appointments;
        this.reservations = reservations;
        this.locks = locks;
        this.validation = validation;
        this.availability = availability;
        this.policy = policy;
        this.rooms = rooms;
        this.clock = clock;
        this.duration = duration;
        this.enabled = enabled;
    }

    public boolean enabled() {
        return enabled;
    }

    Optional<AppointmentProposal> tryHold(Appointment appointment, AppointmentProposal candidate) {
        var ids = resourceIds(candidate);
        locks.acquire(appointment.getPatientId(), resourceReferences(ids));
        if (appointment.getSafetyReferral() != null || appointments.reloadById(appointment.getAppointmentId())
                .map(saved -> saved.getSafetyReferral() != null).orElse(false)) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (!canBook(appointment, candidate, now)) {
            return Optional.empty();
        }
        Instant start = candidate.timeSlot().startTime().atZone(clock.getZone()).toInstant();
        Instant deadline = now.plus(duration);
        if (start.isBefore(deadline)) {
            deadline = start;
        }
        deadline = deadline.truncatedTo(ChronoUnit.MICROS);
        if (!deadline.isAfter(now)) {
            return Optional.empty();
        }
        String id = UUID.randomUUID().toString();
        reservations.save(ResourceReservation.hold(id, appointment.getAppointmentId(), candidate.timeSlot(), ids,
                LocalDateTime.ofInstant(now, clock.getZone()), now, deadline));
        return Optional.of(new AppointmentProposal(candidate.timeSlot(), candidate.doctorId(), candidate.nurseId(),
                candidate.roomId(), candidate.facilityId(), id, deadline));
    }

    boolean canBook(Appointment appointment, AppointmentProposal proposal, Instant now) {
        LocalDateTime localNow = LocalDateTime.ofInstant(now, clock.getZone());
        var rule = policy.forVisitType(appointment.getIntake().visitType());
        return proposal.timeSlot().isFuture(localNow)
                && proposal.satisfies(rule.resourceRequirements())
                && proposal.timeSlot().duration().equals(rule.duration())
                && rooms.findById(proposal.roomId()).filter(room -> room.getFacilityId().equals(proposal.facilityId())).isPresent()
                && validation.validatePatientOverlap(appointment, proposal.timeSlot()).isValid()
                && patientHeldSlots(appointment, now).stream().noneMatch(proposal.timeSlot()::overlaps)
                && resourceReferences(resourceIds(proposal)).stream()
                        .allMatch(resource -> availability.isAvailable(resource, proposal.timeSlot(), now, proposal.holdId()));
    }

    List<TimeSlot> patientHeldSlots(Appointment appointment) {
        return patientHeldSlots(appointment, clock.instant());
    }

    private List<TimeSlot> patientHeldSlots(Appointment appointment, Instant now) {
        return appointments.findByPatientId(appointment.getPatientId()).stream()
                .filter(other -> !appointment.getAppointmentId().equals(other.getAppointmentId()))
                .filter(other -> other.getStatus() == AppointmentStatus.AWAITING_PATIENT_RESPONSE)
                .map(Appointment::getProposal)
                .filter(other -> other != null && other.holdExpiresAt() != null && other.holdExpiresAt().isAfter(now))
                .map(AppointmentProposal::timeSlot)
                .toList();
    }

    ResourceReservation matchingHold(Appointment appointment, AppointmentProposal proposal) {
        return reservations.findById(proposal.holdId())
                .filter(hold -> hold.getStatus() == ResourceReservationStatus.HELD
                        && hold.getAppointmentId().equals(appointment.getAppointmentId())
                        && hold.getTimeSlot().equals(proposal.timeSlot())
                        && hold.getResourceIds().equals(resourceIds(proposal))
                        && proposal.holdExpiresAt().equals(hold.getExpiresAt()))
                .orElseThrow(() -> new AppointmentStatusConflictException("Appointment has no matching temporary reservation"));
    }

    boolean expireIfDue(Appointment appointment, Instant now) {
        var proposal = appointment.getProposal();
        if (appointment.getStatus() != AppointmentStatus.AWAITING_PATIENT_RESPONSE || proposal == null
                || proposal.holdExpiresAt() == null || proposal.holdExpiresAt().isAfter(now)) {
            return false;
        }
        reservations.save(matchingHold(appointment, proposal).expire(now));
        appointment.withdrawHeldProposal(LocalDateTime.ofInstant(now, clock.getZone()));
        appointments.save(appointment);
        return true;
    }

    @Transactional
    public void expireCandidate(ResourceReservation candidate) {
        // Resolve the patient ID before the lock, then refresh the managed appointment under it.
        appointments.findById(candidate.getAppointmentId()).ifPresent(appointment -> {
            locks.acquire(appointment.getPatientId(), resourceReferences(candidate.getResourceIds()));
            appointments.reloadById(candidate.getAppointmentId())
                    .filter(current -> current.getProposal() != null
                            && candidate.getReservationId().equals(current.getProposal().holdId()))
                    .ifPresent(current -> expireIfDue(current, clock.instant()));
        });
    }

    void lockPatient(Appointment appointment) {
        locks.acquire(appointment.getPatientId(), List.of());
    }
}
