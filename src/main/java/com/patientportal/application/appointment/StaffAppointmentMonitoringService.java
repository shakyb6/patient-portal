package com.patientportal.application.appointment;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.triage.AppointmentTriageService;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.repository.AppointmentRepository.AppointmentPage;
import com.patientportal.domain.triage.model.TriageAssessment;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static com.patientportal.application.appointment.StaffAppointmentAccess.visibleAppointment;

@Service
@Transactional(readOnly = true)
public class StaffAppointmentMonitoringService {
    private final StaffAppointmentAccess access;
    private final AppointmentRepository appointments;
    private final TriageAssessmentRepository assessments;
    private final AppointmentTriageService triage;
    private final BookingLocks locks;

    public StaffAppointmentMonitoringService(StaffAppointmentAccess access, AppointmentRepository appointments,
                                             TriageAssessmentRepository assessments, AppointmentTriageService triage,
                                             BookingLocks locks) {
        this.access = access;
        this.appointments = appointments;
        this.assessments = assessments;
        this.triage = triage;
        this.locks = locks;
    }

    public Map<AppointmentStatus, Long> counts(AuthenticatedUser user) {
        access.requireStaff(user);
        return appointments.countSubmittedByStatus();
    }

    public AppointmentPage search(AuthenticatedUser user, String identifier, AppointmentStatus status,
                                  VisitType visitType, int page, int size) {
        access.requireStaff(user);
        String query = identifier == null || identifier.isBlank() ? null : identifier.strip();
        return appointments.searchSubmitted(query, status, visitType, page, size);
    }

    public Appointment detail(AuthenticatedUser user, String id) {
        access.requireStaff(user);
        return visibleAppointment(appointments.findById(id));
    }

    public List<TriageAssessment> triageDetail(AuthenticatedUser user, String id) {
        detail(user, id);
        return orderedAssessments(id);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RetryOutcome retry(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt) {
        Appointment original = detail(user, id);
        locks.acquire(original.getPatientId(), List.of());
        Appointment current = visibleAppointment(appointments.reloadById(id));
        AppointmentBookingService.requireCurrent(current, expectedUpdatedAt);
        Appointment updated = triage.retry(id);
        return new RetryOutcome(updated, orderedAssessments(id));
    }

    private List<TriageAssessment> orderedAssessments(String id) {
        return assessments.findByAppointmentId(id).stream()
                .sorted(Comparator.comparing((TriageAssessment assessment) -> assessment.getAuditHistory().getFirst().occurredAt())
                        .thenComparing(TriageAssessment::getAssessmentId))
                .toList();
    }

    public record RetryOutcome(Appointment appointment, List<TriageAssessment> assessments) {
    }
}
