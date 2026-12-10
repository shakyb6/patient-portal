package com.patientportal.infrastructure.persistence.postgres.resource.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "facilities")
public class FacilityJpaEntity {
    @Id
    @Column(name = "facility_id")
    private String facilityId;

    @Version
    private Long version;

    @Column(nullable = false, updatable = false)
    private String name;

    @Column(nullable = false)
    private boolean active;

    protected FacilityJpaEntity() {
    }

    public FacilityJpaEntity(String facilityId, String name, boolean active) {
        this.facilityId = facilityId;
        this.name = name;
        this.active = active;
    }

    public String getFacilityId() {
        return facilityId;
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        active = false;
    }
}
