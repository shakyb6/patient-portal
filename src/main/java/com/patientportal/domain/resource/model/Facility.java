package com.patientportal.domain.resource.model;

public final class Facility {
    private final String facilityId;
    private final String name;
    private final boolean active;

    private Facility(String facilityId, String name, boolean active) {
        this.facilityId = facilityId;
        this.name = name;
        this.active = active;
    }

    public static Facility create(String facilityId, String name) {
        return restore(facilityId, name, true);
    }

    public static Facility restore(String facilityId, String name, boolean active) {
        if (facilityId == null || facilityId.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("Facility ID and name are required");
        }
        return new Facility(facilityId, name, active);
    }

    public Facility deactivate() {
        return new Facility(facilityId, name, false);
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
}
