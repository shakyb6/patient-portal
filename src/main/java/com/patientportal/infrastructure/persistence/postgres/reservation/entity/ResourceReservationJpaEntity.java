package com.patientportal.infrastructure.persistence.postgres.reservation.entity;

import com.patientportal.domain.appointment.model.ResourceType;
import com.patientportal.infrastructure.persistence.postgres.appointment.entity.AppointmentJpaValues.PreciseTimestamp;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "resource_reservations")
public class ResourceReservationJpaEntity {
    @Id
    @Column(name = "reservation_id")
    private String reservationId;

    @Version
    private Long version;

    @Column(name = "appointment_id", nullable = false, updatable = false)
    private String appointmentId;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "slot_start", precision = 6,
                    nullable = false, updatable = false)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "slot_start_extra_nanos",
                    nullable = false, updatable = false))
    })
    private PreciseTimestamp slotStart;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "slot_end", precision = 6,
                    nullable = false, updatable = false)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "slot_end_extra_nanos",
                    nullable = false, updatable = false))
    })
    private PreciseTimestamp slotEnd;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "reserved_at", precision = 6,
                    nullable = false, updatable = false)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "reserved_at_extra_nanos",
                    nullable = false, updatable = false))
    })
    private PreciseTimestamp reservedAt;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "timestamp", column = @Column(name = "released_at", precision = 6)),
            @AttributeOverride(name = "extraNanos", column = @Column(name = "released_at_extra_nanos"))
    })
    private PreciseTimestamp releasedAt;

    @ElementCollection
    @CollectionTable(name = "resource_reservation_allocations", joinColumns = @JoinColumn(name = "reservation_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "resource_type", nullable = false)
    @Column(name = "resource_id", nullable = false)
    private Map<ResourceType, String> resourceIds = new HashMap<>();

    protected ResourceReservationJpaEntity() {
    }

    public ResourceReservationJpaEntity(
            String reservationId, String appointmentId, PreciseTimestamp slotStart, PreciseTimestamp slotEnd,
            PreciseTimestamp reservedAt, PreciseTimestamp releasedAt, Map<ResourceType, String> resourceIds
    ) {
        this.reservationId = reservationId;
        this.appointmentId = appointmentId;
        this.slotStart = slotStart;
        this.slotEnd = slotEnd;
        this.reservedAt = reservedAt;
        this.releasedAt = releasedAt;
        this.resourceIds.putAll(resourceIds);
    }

    public String getReservationId() {
        return reservationId;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public PreciseTimestamp getSlotStart() {
        return slotStart;
    }

    public PreciseTimestamp getSlotEnd() {
        return slotEnd;
    }

    public PreciseTimestamp getReservedAt() {
        return reservedAt;
    }

    public PreciseTimestamp getReleasedAt() {
        return releasedAt;
    }

    public Map<ResourceType, String> getResourceIds() {
        return Collections.unmodifiableMap(resourceIds);
    }

    public void recordRelease(PreciseTimestamp releasedAt) {
        this.releasedAt = releasedAt;
    }
}
