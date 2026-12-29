package com.patientportal.application.appointment;

import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.notification.NotificationAlerts;
import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.reservation.model.ResourceReservation;
import com.patientportal.domain.reservation.model.ResourceReservationStatus;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static com.patientportal.application.appointment.AppointmentBookingService.currentProposal;
import static com.patientportal.application.appointment.AppointmentBookingService.requireCurrent;
import static com.patientportal.application.appointment.AppointmentBookingService.requireSameProposal;
import static com.patientportal.application.appointment.AppointmentBookingService.resourceIds;
import static com.patientportal.application.appointment.AppointmentBookingService.resourceReferences;

@Service
public class AppointmentLifecycleService {
    private final AppointmentRequestService requests;
    private final AppointmentBookingService booking;
    private final AppointmentRepository appointments;
    private final ResourceReservationRepository reservations;
    private final StaffAppointmentAccess staffAccess;
    private final BookingLocks locks;
    private final ClinicSchedulingPolicy policy;
    private final Clock clock;
    private final NotificationAlerts alerts;

    public AppointmentLifecycleService(
            AppointmentRequestService requests, AppointmentBookingService booking, AppointmentRepository appointments,
            ResourceReservationRepository reservations, StaffAppointmentAccess staffAccess, BookingLocks locks,
            ClinicSchedulingPolicy policy, Clock clock, NotificationAlerts alerts
    ) {
        this.requests = requests;
        this.booking = booking;
        this.appointments = appointments;
        this.reservations = reservations;
        this.staffAccess = staffAccess;
        this.locks = locks;
        this.policy = policy;
        this.clock = clock;
        this.alerts = alerts;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Appointment cancel(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt, String reason) {
        Appointment appointment = lockConfirmed(booking.loadCurrent(user, id, expectedUpdatedAt), expectedUpdatedAt);
        ResourceReservation reservation = matchingReservation(appointment);
        LocalDateTime now = LocalDateTime.now(clock);
        requireModifiable(appointment, now);
        appointment.cancel(reason, now, policy.getCancellationCutoff());
        reservations.save(reservation.release(now));
        appointments.save(appointment);
        alerts.appointmentCancelled(appointment);
        return appointment;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<Appointment> reschedule(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt,
                                  String replacementId, LocalDateTime replacementExpectedUpdatedAt) {
        Appointment original = booking.loadCurrent(user, id, expectedUpdatedAt);
        if (id.equals(replacementId)) {
            throw new AppointmentStatusConflictException("Replacement must be a different appointment");
        }
        Appointment replacement = booking.loadCurrent(user, replacementId, replacementExpectedUpdatedAt);
        AppointmentProposal originalProposal = confirmedProposal(original);
        AppointmentProposal replacementProposal = currentProposal(replacement);
        var replacementIds = resourceIds(replacementProposal);
        var replacementResources = resourceReferences(replacementIds);
        var resources = new ArrayList<>(resourceReferences(resourceIds(originalProposal)));
        resources.addAll(replacementResources);
        locks.acquire(original.getPatientId(), resources);

        original = booking.reloadCurrent(id, expectedUpdatedAt);
        replacement = booking.reloadCurrent(replacementId, replacementExpectedUpdatedAt);
        requireSameProposal(originalProposal, confirmedProposal(original));
        requireSameProposal(replacementProposal, currentProposal(replacement));
        if (booking.expireIfDue(replacement, clock.instant())) {
            return Optional.empty();
        }
        if (original.getIntake().visitType() != replacement.getIntake().visitType()
                || originalProposal.timeSlot().overlaps(replacementProposal.timeSlot())) {
            throw new AppointmentStatusConflictException("Replacement must have the same visit type and a non-overlapping slot");
        }

        ResourceReservation originalReservation = matchingReservation(original);
        requireModifiable(original, LocalDateTime.now(clock));
        booking.requireFuture(replacementProposal.timeSlot());
        boolean bookable = booking.canBook(replacement, replacementProposal, replacementResources);
        Instant decisionInstant = clock.instant();
        if (booking.expireIfDue(replacement, decisionInstant)) {
            return Optional.empty();
        }
        if (!bookable) {
            throw new AppointmentStatusConflictException("The replacement slot is no longer bookable");
        }
        LocalDateTime now = booking.requireFuture(replacementProposal.timeSlot(), decisionInstant);
        requireModifiable(original, now);

        booking.confirmLocked(replacement, replacementProposal, replacementIds, now, decisionInstant);
        original.markRescheduled(replacementId, now, policy.getCancellationCutoff());
        reservations.save(originalReservation.release(now));
        appointments.save(original);
        alerts.appointmentRescheduled(original, replacement);
        return Optional.of(replacement);
    }

    @Transactional(readOnly = true)
    public List<Appointment> upcoming(AuthenticatedUser user) {
        return listBookings(user, true);
    }

    @Transactional(readOnly = true)
    public List<Appointment> history(AuthenticatedUser user) {
        return listBookings(user, false);
    }

    @Transactional(readOnly = true)
    public List<Appointment> confirmedBookings(AuthenticatedUser user) {
        requests.ensureActivePatientAccount(user);
        Comparator<Appointment> byStart = Comparator.comparing(appointment -> appointment.getProposal().timeSlot().startTime());
        return appointments.findByPatientId(user.holderId()).stream()
                .filter(AppointmentLifecycleService::isConfirmedBooking)
                .sorted(byStart.thenComparing(Appointment::getAppointmentId))
                .toList();
    }

    @Transactional(readOnly = true)
    public Appointment confirmedBooking(AuthenticatedUser user, String id) {
        requests.ensureActivePatientAccount(user);
        Appointment appointment = requests.getMyAppointment(user, id);
        if (!isConfirmedBooking(appointment)) {
            throw new AppointmentNotFoundException("Appointment not found");
        }
        return appointment;
    }

    private static boolean isConfirmedBooking(Appointment appointment) {
        return appointment.getStatus() == AppointmentStatus.CONFIRMED
                && appointment.getConfirmedAt() != null && appointment.getProposal() != null;
    }

    private List<Appointment> listBookings(AuthenticatedUser user, boolean upcoming) {
        requests.ensureActivePatientAccount(user);
        LocalDateTime now = LocalDateTime.now(clock);
        Comparator<Appointment> byStart = Comparator.comparing(appointment -> appointment.getProposal().timeSlot().startTime());
        if (!upcoming) {
            byStart = byStart.reversed();
        }
        return appointments.findByPatientId(user.holderId()).stream()
                .filter(appointment -> appointment.getConfirmedAt() != null)
                .filter(appointment -> upcoming == (appointment.getStatus() == AppointmentStatus.CONFIRMED
                        && appointment.getProposal().timeSlot().isFuture(now)))
                .sorted(byStart.thenComparing(Appointment::getAppointmentId))
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Appointment complete(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt) {
        return recordAttendance(user, id, expectedUpdatedAt, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Appointment markNoShow(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt) {
        return recordAttendance(user, id, expectedUpdatedAt, true);
    }

    private Appointment recordAttendance(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt, boolean noShow) {
        staffAccess.requireStaff(user);
        Appointment current = StaffAppointmentAccess.visibleAppointment(appointments.findById(id));
        Appointment appointment = lockConfirmed(requireCurrent(current, expectedUpdatedAt), expectedUpdatedAt);
        var slot = matchingReservation(appointment).getTimeSlot();
        LocalDateTime now = LocalDateTime.now(clock);
        if (now.isBefore(noShow ? slot.endTime() : slot.startTime())) {
            throw new AppointmentStatusConflictException("Appointment is too early to record attendance");
        }
        if (noShow) {
            appointment.markNoShow(now);
        } else {
            appointment.complete(now);
        }
        appointments.save(appointment);
        return appointment;
    }

    private Appointment lockConfirmed(Appointment appointment, LocalDateTime expectedUpdatedAt) {
        AppointmentProposal proposal = confirmedProposal(appointment);
        locks.acquire(appointment.getPatientId(), resourceReferences(resourceIds(proposal)));
        Appointment current = booking.reloadCurrent(appointment.getAppointmentId(), expectedUpdatedAt);
        requireSameProposal(proposal, confirmedProposal(current));
        return current;
    }

    private static AppointmentProposal confirmedProposal(Appointment appointment) {
        if (appointment.getStatus() != AppointmentStatus.CONFIRMED || appointment.getProposal() == null) {
            throw new AppointmentStatusConflictException("Appointment must be confirmed");
        }
        return appointment.getProposal();
    }

    private ResourceReservation matchingReservation(Appointment appointment) {
        String id = appointment.getReservationId();
        AppointmentProposal proposal = appointment.getProposal();
        if (id == null) {
            throw new AppointmentStatusConflictException("Appointment has no linked reservation");
        }
        return reservations.findById(id)
                .filter(reservation -> reservation.getStatus() == ResourceReservationStatus.RESERVED
                        && reservation.getAppointmentId().equals(appointment.getAppointmentId())
                        && reservation.getTimeSlot().equals(proposal.timeSlot())
                        && reservation.getResourceIds().equals(resourceIds(proposal)))
                .orElseThrow(() -> new AppointmentStatusConflictException("Appointment has no matching active reservation"));
    }

    private void requireModifiable(Appointment appointment, LocalDateTime now) {
        if (!appointment.canModify(now, policy.getCancellationCutoff())) {
            throw new AppointmentStatusConflictException("Appointment modification deadline has passed");
        }
    }

}
