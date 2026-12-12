package com.patientportal.infrastructure.scheduling;

import com.patientportal.application.appointment.ProposalHolds;
import com.patientportal.domain.reservation.repository.ResourceReservationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.concurrent.TimeUnit;

@Component
public class ProposalHoldExpiryJob {
    private final ResourceReservationRepository reservations;
    private final ProposalHolds holds;
    private final Clock clock;

    public ProposalHoldExpiryJob(ResourceReservationRepository reservations, ProposalHolds holds, Clock clock) {
        this.reservations = reservations;
        this.holds = holds;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void expireHolds() {
        reservations.findExpiredHolds(clock.instant(), 100).forEach(holds::expireCandidate);
    }
}
