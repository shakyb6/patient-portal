package com.patientportal.application.appointment;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.notification.NotificationAlerts;
import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.policy.VisitSchedulingPolicy;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.service.AppointmentValidationService;
import com.patientportal.domain.reservation.model.ResourceReservation;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.service.ResourceAvailabilityService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.patientportal.domain.appointment.model.ResourceType.DOCTOR;
import static com.patientportal.domain.appointment.model.ResourceType.FACILITY;
import static com.patientportal.domain.appointment.model.ResourceType.NURSE;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;

@Service
public class AppointmentBookingService {
    private final AppointmentRequestService requests;
    private final AppointmentRepository appointments;
    private final ResourceReservationRepository reservations;
    private final AppointmentValidationService validation;
    private final VisitSchedulingPolicy visitPolicy;
    private final ResourceAvailabilityService availability;
    private final RoomRepository rooms;
    private final AutomaticAppointmentProposalService proposals;
    private final BookingLocks locks;
    private final Clock clock;
    private final NotificationAlerts alerts;
    private final Optional<ProposalHolds> holds;

    public AppointmentBookingService(
            AppointmentRequestService requests, AppointmentRepository appointments, ResourceReservationRepository reservations,
            AppointmentValidationService validation, VisitSchedulingPolicy visitPolicy, ResourceAvailabilityService availability,
            RoomRepository rooms, AutomaticAppointmentProposalService proposals, BookingLocks locks, Clock clock,
            NotificationAlerts alerts, Optional<ProposalHolds> holds
    ) {
        this.requests = requests;
        this.appointments = appointments;
        this.reservations = reservations;
        this.validation = validation;
        this.visitPolicy = visitPolicy;
        this.availability = availability;
        this.rooms = rooms;
        this.proposals = proposals;
        this.locks = locks;
        this.clock = clock;
        this.alerts = alerts;
        this.holds = holds;
    }

    // An empty result signals a booking conflict whose reset must commit.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<Appointment> accept(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt) {
        Appointment appointment = loadCurrent(user, id, expectedUpdatedAt);
        AppointmentProposal proposal = currentProposal(appointment);
        Map<ResourceType, String> resourceIds = resourceIds(proposal);
        List<ResourceReference> resources = resourceReferences(resourceIds);

        locks.acquire(appointment.getPatientId(), resources);
        appointment = reloadCurrent(id, expectedUpdatedAt);
        requireSameProposal(proposal, currentProposal(appointment));
        if (expireIfDue(appointment, clock.instant())) {
            return Optional.empty();
        }
        requireFuture(proposal.timeSlot());

        boolean bookable = canBook(appointment, proposal, resources);
        Instant decisionInstant = clock.instant();
        if (expireIfDue(appointment, decisionInstant)) {
            return Optional.empty();
        }
        LocalDateTime decisionTime = requireFuture(proposal.timeSlot(), decisionInstant);
        if (!bookable) {
            releaseHold(appointment, proposal, decisionTime);
            appointment.acceptProposal(decisionTime);
            appointment.reservationFailed(decisionTime);
            appointments.save(appointment);
            return Optional.empty();
        }

        confirmLocked(appointment, proposal, resourceIds, decisionTime, decisionInstant);
        alerts.appointmentConfirmed(appointment);
        return Optional.of(appointment);
    }

    void confirmLocked(Appointment appointment, AppointmentProposal proposal,
                       Map<ResourceType, String> resourceIds, LocalDateTime decisionTime, Instant decisionInstant) {
        appointment.acceptProposal(decisionTime);
        ResourceReservation reservation = proposal.holdId() == null
                ? ResourceReservation.reserve(UUID.randomUUID().toString(), appointment.getAppointmentId(),
                        proposal.timeSlot(), resourceIds, decisionTime)
                : holds.orElseThrow().matchingHold(appointment, proposal).promote(decisionInstant);
        reservations.save(reservation);
        appointment.confirm("APT-" + UUID.randomUUID(), reservation.getReservationId(), decisionTime);
        appointments.save(appointment);
    }

    @Transactional
    public Optional<Appointment> reject(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt) {
        Appointment appointment = loadCurrent(user, id, expectedUpdatedAt);
        AppointmentProposal proposal = currentProposal(appointment);
        if (proposal.holdId() != null) {
            locks.acquire(appointment.getPatientId(), resourceReferences(resourceIds(proposal)));
            appointment = reloadCurrent(id, expectedUpdatedAt);
            requireSameProposal(proposal, currentProposal(appointment));
        }
        Instant instant = clock.instant();
        if (expireIfDue(appointment, instant)) {
            return Optional.empty();
        }
        var now = LocalDateTime.ofInstant(instant, clock.getZone());
        releaseHold(appointment, proposal, now);
        appointment.rejectProposal(now);
        appointments.save(appointment);
        return Optional.of(appointment);
    }

    @Transactional
    public Appointment alternative(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt) {
        Appointment appointment = loadCurrent(user, id, expectedUpdatedAt);
        if (appointment.getStatus() == AppointmentStatus.AWAITING_PATIENT_RESPONSE && appointment.getProposal() != null
                && appointment.getProposal().holdId() != null) {
            // An expired hold already stopped blocking resources. Lock only the patient before generating a new candidate.
            locks.acquire(appointment.getPatientId(), List.of());
            appointment = reloadCurrent(id, expectedUpdatedAt);
            if (!expireIfDue(appointment, clock.instant())) {
                throw new AppointmentStatusConflictException("Appointment already has an active proposal");
            }
        }
        LocalDateTime now = LocalDateTime.now(clock);
        TimeSlot excluded = null;
        var intake = appointment.getIntake();
        var visitType = intake == null ? null : intake.visitType();
        boolean validatedPlannedService = appointment.getStatus() == AppointmentStatus.VALIDATED
                && visitType != null && !visitType.usesMlTriage();
        if (appointment.getStatus() == AppointmentStatus.PROPOSAL_REJECTED) {
            if (appointment.getProposal() != null) {
                excluded = appointment.getProposal().timeSlot();
            }
            appointment.requestAnotherProposal(now);
        } else if (appointment.getStatus() != AppointmentStatus.AWAITING_PROPOSAL && !validatedPlannedService) {
            throw new AppointmentStatusConflictException("Appointment is not ready for an alternative proposal");
        }
        proposals.submitIfReady(appointment, now, excluded);
        appointments.save(appointment);
        return appointment;
    }

    Appointment loadCurrent(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt) {
        Appointment appointment = requests.findOwnedForMutation(user, id);
        return requireCurrent(appointment, expectedUpdatedAt);
    }

    Appointment reloadCurrent(String id, LocalDateTime expectedUpdatedAt) {
        Appointment appointment = appointments.reloadById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found"));
        return requireCurrent(appointment, expectedUpdatedAt);
    }

    static Appointment requireCurrent(Appointment appointment, LocalDateTime expectedUpdatedAt) {
        if (!appointment.getUpdatedAt().equals(expectedUpdatedAt)) {
            throw new AppointmentStatusConflictException("Appointment was updated by another request");
        }
        return appointment;
    }

    static AppointmentProposal currentProposal(Appointment appointment) {
        if (appointment.getStatus() != AppointmentStatus.AWAITING_PATIENT_RESPONSE || appointment.getProposal() == null) {
            throw new AppointmentStatusConflictException("Appointment has no proposal awaiting a response");
        }
        return appointment.getProposal();
    }

    static void requireSameProposal(AppointmentProposal previous, AppointmentProposal current) {
        if (!previous.equals(current)) {
            throw new AppointmentStatusConflictException("The appointment proposal has changed");
        }
    }

    LocalDateTime requireFuture(TimeSlot slot) {
        return requireFuture(slot, clock.instant());
    }

    LocalDateTime requireFuture(TimeSlot slot, Instant instant) {
        LocalDateTime now = LocalDateTime.ofInstant(instant, clock.getZone());
        if (!slot.isFuture(now)) {
            throw new AppointmentStatusConflictException("The proposed appointment time has expired");
        }
        return now;
    }

    boolean canBook(Appointment appointment, AppointmentProposal proposal, List<ResourceReference> resources) {
        if (holds.isPresent()) {
            if (proposal.holdId() != null) {
                holds.get().matchingHold(appointment, proposal);
            }
            return holds.get().canBook(appointment, proposal, clock.instant());
        }
        var rule = visitPolicy.forVisitType(appointment.getIntake().visitType());
        TimeSlot slot = proposal.timeSlot();
        return proposal.satisfies(rule.resourceRequirements())
                && slot.duration().equals(rule.duration())
                && rooms.findById(proposal.roomId())
                        .filter(room -> room.getFacilityId().equals(proposal.facilityId())).isPresent()
                && validation.validatePatientOverlap(appointment, slot).isValid()
                && resources.stream().allMatch(resource -> availability.isAvailable(resource, slot));
    }

    boolean expireIfDue(Appointment appointment, Instant now) {
        return holds.isPresent() && holds.get().expireIfDue(appointment, now);
    }

    private void releaseHold(Appointment appointment, AppointmentProposal proposal, LocalDateTime now) {
        if (proposal.holdId() != null) {
            reservations.save(holds.orElseThrow().matchingHold(appointment, proposal).release(now));
        }
    }

    static List<ResourceReference> resourceReferences(Map<ResourceType, String> ids) {
        return ids.entrySet().stream()
                .map(entry -> new ResourceReference(entry.getKey(), entry.getValue())).toList();
    }

    static Map<ResourceType, String> resourceIds(AppointmentProposal proposal) {
        Map<ResourceType, String> ids = new EnumMap<>(ResourceType.class);
        ids.put(FACILITY, proposal.facilityId());
        addResource(ids, ROOM, proposal.roomId());
        addResource(ids, DOCTOR, proposal.doctorId());
        addResource(ids, NURSE, proposal.nurseId());
        return ids;
    }

    private static void addResource(Map<ResourceType, String> ids, ResourceType type, String id) {
        if (id != null && !id.isBlank()) {
            ids.put(type, id);
        }
    }
}
