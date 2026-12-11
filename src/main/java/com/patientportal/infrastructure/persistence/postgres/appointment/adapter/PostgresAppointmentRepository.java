package com.patientportal.infrastructure.persistence.postgres.appointment.adapter;

import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentState;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.repository.AppointmentRepository;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.appointment.mapper.AppointmentMapper;
import com.patientportal.infrastructure.persistence.postgres.appointment.repository.AppointmentJpaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresAppointmentRepository implements AppointmentRepository {
    private final AppointmentJpaRepository jpaRepository;
    private final AppointmentMapper mapper;
    @PersistenceContext
    private EntityManager entityManager;

    public PostgresAppointmentRepository(AppointmentJpaRepository jpaRepository, AppointmentMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void save(Appointment appointment) {
        if (appointment == null) {
            throw new IllegalArgumentException("Appointment is required");
        }

        AppointmentState state = appointment.snapshot();
        var existing = jpaRepository.findById(state.appointmentId());
        if (existing.isPresent()) {
            AppointmentJpaEntity entity = existing.get();
            if (!entity.getPatientId().equals(state.patientId())) {
                throw new IllegalArgumentException("Appointment patient cannot be changed");
            }
            mapper.updateEntity(state, entity);
            return;
        }

        AppointmentJpaEntity entity = new AppointmentJpaEntity(state.appointmentId(), state.patientId());
        mapper.updateEntity(state, entity);
        jpaRepository.save(entity);
    }

    @Override
    @Transactional
    public void deleteDraft(Appointment appointment) {
        // The ownership and revision check has already loaded this version in the same transaction.
        AppointmentJpaEntity entity = jpaRepository.findById(appointment.getAppointmentId())
                .orElseThrow(() -> new AppointmentStatusConflictException("Appointment was updated by another request"));
        entityManager.remove(entity);
    }

    @Override
    public Optional<Appointment> findById(String appointmentId) {
        return jpaRepository.findById(appointmentId).map(mapper::toDomain);
    }

    @Override
    public Optional<Appointment> reloadById(String appointmentId) {
        return jpaRepository.findById(appointmentId).map(entity -> {
            entityManager.refresh(entity);
            return mapper.toDomain(entity);
        });
    }

    @Override
    public Optional<Appointment> findByRequestReference(String requestReference) {
        if (requestReference == null || requestReference.isBlank()) {
            return Optional.empty();
        }
        return jpaRepository.findByRequestReference(requestReference).map(mapper::toDomain);
    }

    @Override
    public Optional<Appointment> findByAppointmentNumber(String appointmentNumber) {
        if (appointmentNumber == null || appointmentNumber.isBlank()) {
            return Optional.empty();
        }
        return jpaRepository.findByAppointmentNumber(appointmentNumber).map(mapper::toDomain);
    }

    @Override
    public List<Appointment> findByPatientId(String patientId) {
        return jpaRepository.findByPatientId(patientId).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<Appointment> findAll() {
        return jpaRepository.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    public AppointmentPage searchSubmitted(String identifier, AppointmentStatus status, VisitType visitType,
                                           int page, int size) {
        var result = jpaRepository.searchSubmitted(identifier, status, visitType, PageRequest.of(page, size));
        return new AppointmentPage(result.getContent().stream().map(mapper::toSummary).toList(), result.getTotalElements());
    }

    @Override
    public Map<AppointmentStatus, Long> countSubmittedByStatus() {
        Map<AppointmentStatus, Long> counts = new EnumMap<>(AppointmentStatus.class);
        jpaRepository.countSubmittedByStatus().forEach(count -> counts.put(count.getStatus(), count.getTotal()));
        return counts;
    }

    @Override
    public List<ReminderCandidate> findConfirmedReminderCandidates(LocalDateTime from, LocalDateTime until) {
        return jpaRepository.findConfirmedReminderCandidates(from, until).stream()
                .map(candidate -> new ReminderCandidate(candidate.getAppointmentId(), candidate.getPatientId()))
                .toList();
    }
}
