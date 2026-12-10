package com.patientportal.infrastructure.persistence.postgres.resource.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "rooms")
public class RoomJpaEntity {
    @Id
    @Column(name = "room_id")
    private String roomId;

    @Version
    private Long version;

    @Column(nullable = false, updatable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "facility_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_rooms_facility"))
    private FacilityJpaEntity facility;

    @Column(nullable = false)
    private boolean active;

    protected RoomJpaEntity() {
    }

    public RoomJpaEntity(String roomId, String name, FacilityJpaEntity facility, boolean active) {
        this.roomId = roomId;
        this.name = name;
        this.facility = facility;
        this.active = active;
    }

    public String getRoomId() {
        return roomId;
    }

    public String getName() {
        return name;
    }

    public String getFacilityId() {
        return facility.getFacilityId();
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        active = false;
    }
}
