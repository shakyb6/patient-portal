package com.patientportal.domain.resource.repository;

import com.patientportal.domain.resource.model.Room;

import java.util.List;
import java.util.Optional;

public interface RoomRepository {
    void save(Room room);

    Optional<Room> findById(String roomId);

    List<Room> findActiveByFacilityId(String facilityId);
}
