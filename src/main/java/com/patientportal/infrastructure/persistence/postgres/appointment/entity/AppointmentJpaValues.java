package com.patientportal.infrastructure.persistence.postgres.appointment.entity;

import com.patientportal.domain.appointment.model.VisitType;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public final class AppointmentJpaValues {
    private AppointmentJpaValues() {
    }

    // A presence column distinguishes an incomplete value object from an absent one.
    @Embeddable
    public record Intake(
            boolean present,
            @Enumerated(EnumType.STRING) VisitType visitType,
            @Column(columnDefinition = "text") String reasonForVisit,
            @Column(columnDefinition = "text") String symptoms,
            @Column(columnDefinition = "text") String symptomDuration
    ) {
    }

    // An empty collection table represents either an unspecified or explicitly empty collection.
    @Embeddable
    public record Clinical(
            Integer age,
            Boolean pregnant,
            Boolean takingMedication,
            boolean chronicConditionsSpecified,
            boolean currentMedicationsSpecified,
            boolean allergiesSpecified
    ) {
    }

    @Embeddable
    public record Preferences(
            boolean present,
            String preferredDoctorId,
            String preferredFacilityId,
            LocalDate preferredDate,
            Long preferredStartNanoOfDay,
            Long preferredEndNanoOfDay
    ) {
    }

    @Embeddable
    public record Resources(boolean resourcesSpecified) {
    }

    @Embeddable
    public record Consent(boolean present, Boolean automatedTriageAccepted, Boolean informationConfirmed) {
    }

    @Embeddable
    public record Proposal(
            @Embedded
            @AttributeOverrides({
                    @AttributeOverride(name = "timestamp", column = @Column(name = "proposal_start", precision = 6)),
                    @AttributeOverride(name = "extraNanos", column = @Column(name = "proposal_start_extra_nanos"))
            })
            PreciseTimestamp start,
            @Embedded
            @AttributeOverrides({
                    @AttributeOverride(name = "timestamp", column = @Column(name = "proposal_end", precision = 6)),
                    @AttributeOverride(name = "extraNanos", column = @Column(name = "proposal_end_extra_nanos"))
            })
            PreciseTimestamp end,
            @Column(name = "proposed_doctor_id") String doctorId,
            @Column(name = "proposed_nurse_id") String nurseId,
            @Column(name = "proposed_room_id") String roomId,
            @Column(name = "proposed_facility_id") String facilityId,
            @Column(name = "proposal_hold_id") String holdId,
            @Column(name = "proposal_hold_expires_at") java.time.Instant holdExpiresAt
    ) {
    }

    @Embeddable
    public record Error(
            @Column(name = "error_present", nullable = false) boolean present,
            @Column(name = "error_field", columnDefinition = "text") String field,
            @Column(name = "error_message", columnDefinition = "text") String message
    ) {
    }

    // PostgreSQL stores timestamps at microsecond precision. Keep the remaining nanoseconds separately.
    @Embeddable
    public record PreciseTimestamp(LocalDateTime timestamp, int extraNanos) {
        public static PreciseTimestamp from(LocalDateTime value) {
            if (value == null) {
                return null;
            }
            return new PreciseTimestamp(value.truncatedTo(ChronoUnit.MICROS), value.getNano() % 1_000);
        }

        public LocalDateTime toLocalDateTime() {
            return timestamp.plusNanos(extraNanos);
        }
    }
}
