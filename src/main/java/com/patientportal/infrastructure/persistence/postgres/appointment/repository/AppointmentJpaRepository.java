package com.patientportal.infrastructure.persistence.postgres.appointment.repository;

import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentJpaRepository extends JpaRepository<AppointmentJpaEntity, String> {
    String SUBMITTED = """
            a.status <> com.patientportal.domain.appointment.model.AppointmentStatus.DRAFT
            and a.submittedAt.timestamp is not null
            """;

    Optional<AppointmentJpaEntity> findByRequestReference(String requestReference);

    Optional<AppointmentJpaEntity> findByAppointmentNumber(String appointmentNumber);

    List<AppointmentJpaEntity> findByPatientId(String patientId);

    @Query("select a from AppointmentJpaEntity a where " + SUBMITTED + """
            and (:identifier is null or a.appointmentId = :identifier
                 or a.requestReference = :identifier or a.appointmentNumber = :identifier)
            and (:status is null or a.status = :status)
            and (:visitType is null or a.intake.visitType = :visitType)
            order by a.updatedAt.timestamp desc, a.updatedAt.extraNanos desc, a.appointmentId asc
            """)
    Page<AppointmentJpaEntity> searchSubmitted(String identifier, AppointmentStatus status, VisitType visitType,
                                               Pageable pageable);

    @Query("select a.status as status, count(a) as total from AppointmentJpaEntity a where "
            + SUBMITTED + " group by a.status")
    List<StatusCount> countSubmittedByStatus();

    @Query("""
            select a.appointmentId as appointmentId, a.patientId as patientId
            from AppointmentJpaEntity a
            where a.status = com.patientportal.domain.appointment.model.AppointmentStatus.CONFIRMED
              and a.proposal.start.timestamp >= :fromTime and a.proposal.start.timestamp < :untilTime
            """)
    List<ReminderCandidateRow> findConfirmedReminderCandidates(LocalDateTime fromTime, LocalDateTime untilTime);

    interface ReminderCandidateRow {
        String getAppointmentId();

        String getPatientId();
    }

    interface StatusCount {
        AppointmentStatus getStatus();

        long getTotal();
    }
}
