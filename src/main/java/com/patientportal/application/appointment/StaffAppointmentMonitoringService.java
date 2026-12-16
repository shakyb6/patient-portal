package com.patientportal.application.appointment;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.triage.AppointmentTriageService;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.domain.appointment.repository.AppointmentRepository.AppointmentPage;
import com.patientportal.domain.appointment.model.AppointmentSummary;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.triage.model.TriageAssessment;
import com.patientportal.domain.triage.repository.TriageAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.patientportal.application.appointment.StaffAppointmentAccess.visibleAppointment;

@Service
@Transactional(readOnly = true)
public class StaffAppointmentMonitoringService {
    private final StaffAppointmentAccess access;
    private final AppointmentRepository appointments;
    private final TriageAssessmentRepository assessments;
    private final AppointmentTriageService triage;
    private final BookingLocks locks;
    private final PatientRepository patients;

    public StaffAppointmentMonitoringService(StaffAppointmentAccess access, AppointmentRepository appointments,
                                             TriageAssessmentRepository assessments, AppointmentTriageService triage,
                                             BookingLocks locks, PatientRepository patients) {
        this.access = access;
        this.appointments = appointments;
        this.assessments = assessments;
        this.triage = triage;
        this.locks = locks;
        this.patients = patients;
    }

    public Map<AppointmentStatus, Long> counts(AuthenticatedUser user) {
        access.requireStaff(user);
        return appointments.countSubmittedByStatus();
    }

    public SearchOutcome search(AuthenticatedUser user, String identifier, AppointmentStatus status,
                                  VisitType visitType, int page, int size) {
        access.requireStaff(user);
        String query = identifier == null || identifier.isBlank() ? null : identifier.strip();
        var results = appointments.searchSubmitted(query, status, visitType, page, size);
        var patientIds = results.items().stream().map(AppointmentSummary::patientId).collect(Collectors.toSet());
        Map<String, String> names = patientIds.isEmpty() ? Map.of() : patients.findAllById(patientIds).stream()
                .collect(Collectors.toMap(Patient::getPatientId, Patient::getFullName));
        return new SearchOutcome(results, names);
    }

    public DetailOutcome detail(AuthenticatedUser user, String id) {
        return withPatientName(findVisible(user, id));
    }

    private Appointment findVisible(AuthenticatedUser user, String id) {
        access.requireStaff(user);
        return visibleAppointment(appointments.findById(id));
    }

    private DetailOutcome withPatientName(Appointment appointment) {
        return new DetailOutcome(appointment, patients.findById(appointment.getPatientId())
                .map(Patient::getFullName).orElse(null));
    }

    public List<TriageAssessment> triageDetail(AuthenticatedUser user, String id) {
        findVisible(user, id);
        return orderedAssessments(id);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RetryOutcome retry(AuthenticatedUser user, String id, LocalDateTime expectedUpdatedAt) {
        Appointment original = findVisible(user, id);
        locks.acquire(original.getPatientId(), List.of());
        Appointment current = visibleAppointment(appointments.reloadById(id));
        AppointmentBookingService.requireCurrent(current, expectedUpdatedAt);
        Appointment updated = triage.retry(id);
        return new RetryOutcome(withPatientName(updated), orderedAssessments(id));
    }

    private List<TriageAssessment> orderedAssessments(String id) {
        return assessments.findByAppointmentId(id).stream()
                .sorted(Comparator.comparing((TriageAssessment assessment) -> assessment.getAuditHistory().getFirst().occurredAt())
                        .thenComparing(TriageAssessment::getAssessmentId))
                .toList();
    }

    public record SearchOutcome(AppointmentPage page, Map<String, String> patientNames) {
    }

    public record DetailOutcome(Appointment appointment, String patientName) {
    }

    public record RetryOutcome(DetailOutcome detail, List<TriageAssessment> assessments) {
    }
}
