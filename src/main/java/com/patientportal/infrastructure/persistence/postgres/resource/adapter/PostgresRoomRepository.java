package com.patientportal.infrastructure.persistence.postgres.resource.adapter;

import com.patientportal.domain.resource.model.Room;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.RoomMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.repository.FacilityJpaRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.repository.RoomJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresRoomRepository implements RoomRepository {
    private final RoomJpaRepository jpaRepository;
    private final FacilityJpaRepository facilities;
    private final RoomMapper mapper;

    public PostgresRoomRepository(RoomJpaRepository jpaRepository, FacilityJpaRepository facilities, RoomMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.facilities = facilities;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void save(Room room) {
        Objects.requireNonNull(room, "Room is required");
        var existing = jpaRepository.findById(room.getRoomId());
        if (existing.isPresent()) {
            mapper.updateEntity(room, existing.get());
            return;
        }
        var facility = facilities.findById(room.getFacilityId())
                .orElseThrow(() -> new IllegalArgumentException("Room facility does not exist"));
        jpaRepository.save(mapper.toNewEntity(room, facility));
    }

    @Override
    public Optional<Room> findById(String roomId) {
        return jpaRepository.findById(roomId).map(mapper::toDomain);
    }

    @Override
    public List<Room> findActiveByFacilityId(String facilityId) {
        return jpaRepository.findByFacility_FacilityIdAndActiveTrue(facilityId)
                .stream().map(mapper::toDomain).toList();
    }
}
