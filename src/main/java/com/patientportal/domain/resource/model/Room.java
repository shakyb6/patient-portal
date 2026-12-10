package com.patientportal.domain.resource.model;

public final class Room {
    private final String roomId;
    private final String name;
    private final String facilityId;
    private final boolean active;

    private Room(String roomId, String name, String facilityId, boolean active) {
        this.roomId = roomId;
        this.name = name;
        this.facilityId = facilityId;
        this.active = active;
    }

    public static Room create(String roomId, String name, Facility facility) {
        if (facility == null) {
            throw new IllegalArgumentException("Room facility is required");
        }
        return restore(roomId, name, facility.getFacilityId(), true);
    }

    public static Room restore(String roomId, String name, String facilityId, boolean active) {
        if (roomId == null || roomId.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("Room ID and name are required");
        }
        if (facilityId == null || facilityId.isBlank()) {
            throw new IllegalArgumentException("Room facility is required");
        }
        return new Room(roomId, name, facilityId, active);
    }

    public Room deactivate() {
        return new Room(roomId, name, facilityId, false);
    }

    public String getRoomId() {
        return roomId;
    }

    public String getName() {
        return name;
    }

    public String getFacilityId() {
        return facilityId;
    }

    public boolean isActive() {
        return active;
    }
}
