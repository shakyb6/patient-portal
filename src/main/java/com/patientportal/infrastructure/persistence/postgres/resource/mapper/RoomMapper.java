package com.patientportal.infrastructure.persistence.postgres.resource.mapper;

import com.patientportal.domain.resource.model.Room;
import com.patientportal.infrastructure.persistence.postgres.resource.entity.FacilityJpaEntity;
import com.patientportal.infrastructure.persistence.postgres.resource.entity.RoomJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class RoomMapper {
    public Room toDomain(RoomJpaEntity entity) {
        return Room.restore(entity.getRoomId(), entity.getName(), entity.getFacilityId(), entity.isActive());
    }

    public RoomJpaEntity toNewEntity(Room room, FacilityJpaEntity facility) {
        return new RoomJpaEntity(room.getRoomId(), room.getName(), facility, room.isActive());
    }

    public void updateEntity(Room room, RoomJpaEntity entity) {
        if (!entity.getName().equals(room.getName()) || !entity.getFacilityId().equals(room.getFacilityId())) {
            throw new IllegalArgumentException("Room name and facility cannot be changed");
        }
        if (!entity.isActive() && room.isActive()) {
            throw new IllegalArgumentException("A deactivated room cannot be reactivated");
        }
        if (!room.isActive()) {
            entity.deactivate();
        }
    }
}
