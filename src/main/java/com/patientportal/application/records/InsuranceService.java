package com.patientportal.application.records;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.notification.NotificationAlerts;
import com.patientportal.domain.records.model.InsurancePolicy;
import com.patientportal.domain.records.repository.InsurancePolicyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class InsuranceService {
    private final InsurancePolicyRepository policies;
    private final Clock clock;
    private final NotificationAlerts alerts;

    public InsuranceService(InsurancePolicyRepository policies, Clock clock, NotificationAlerts alerts) {
        this.policies = policies;
        this.clock = clock;
        this.alerts = alerts;
    }

    @Transactional
    public InsurancePolicy submit(AuthenticatedUser user, String insurerName, String memberNumber, String groupNumber) {
        String patientId = RecordsAccess.patientId(user);
        var policy = InsurancePolicy.submit(UUID.randomUUID().toString(), patientId, insurerName, memberNumber,
                groupNumber, clock.instant().truncatedTo(ChronoUnit.MICROS));
        policies.add(policy);
        return policy;
    }

    public List<InsurancePolicy> listOwn(AuthenticatedUser user) {
        return policies.findByPatientId(RecordsAccess.patientId(user));
    }

    public InsurancePolicy getOwn(AuthenticatedUser user, String id) {
        return policies.findByIdAndPatientId(id, RecordsAccess.patientId(user))
                .orElseThrow(PatientRecordNotFoundException::new);
    }

    public InsurancePolicyRepository.PendingPage listPending(AuthenticatedUser user, int page, int size) {
        RecordsAccess.officeStaffId(user);
        return policies.findPending(page, size);
    }

    public InsurancePolicy getForReview(AuthenticatedUser user, String id) {
        RecordsAccess.officeStaffId(user);
        return findForReview(id);
    }

    @Transactional
    public InsurancePolicy review(AuthenticatedUser user, String id, InsurancePolicy.Status status, String reason) {
        String staffId = RecordsAccess.officeStaffId(user);
        var reviewed = findForReview(id).review(status, staffId, clock.instant().truncatedTo(ChronoUnit.MICROS), reason);
        policies.saveDecision(reviewed);
        alerts.insuranceDecided(reviewed);
        return reviewed;
    }

    private InsurancePolicy findForReview(String id) {
        return policies.findById(id).orElseThrow(PatientRecordNotFoundException::new);
    }
}
