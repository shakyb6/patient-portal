package com.patientportal.infrastructure.persistence.postgres.resource.adapter;

import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.model.WorkingSchedule;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.repository.WorkingScheduleRepository;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.WorkingScheduleMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.repository.WorkingScheduleJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresWorkingScheduleRepository implements WorkingScheduleRepository {
    private final WorkingScheduleJpaRepository jpaRepository;
    private final WorkingScheduleMapper mapper;
    private final FacilityRepository facilities;
    private final RoomRepository rooms;
    private final StaffRepository staff;

    public PostgresWorkingScheduleRepository(
            WorkingScheduleJpaRepository jpaRepository, WorkingScheduleMapper mapper,
            FacilityRepository facilities, RoomRepository rooms, StaffRepository staff
    ) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
        this.facilities = facilities;
        this.rooms = rooms;
        this.staff = staff;
    }

    @Override
    @Transactional
    public void save(WorkingSchedule schedule) {
        Objects.requireNonNull(schedule, "Working schedule is required");
        ResourceReference resource = schedule.getResource();
        if (!resourceExists(resource)) {
            throw new IllegalArgumentException("Working schedule resource does not exist or has a different type");
        }

        var existing = jpaRepository.findById(mapper.toId(resource));
        if (existing.isPresent()) {
            mapper.updateEntity(schedule, existing.get());
            return;
        }
        jpaRepository.save(mapper.toNewEntity(schedule));
    }

    @Override
    public Optional<WorkingSchedule> findByResource(ResourceReference resource) {
        return jpaRepository.findById(mapper.toId(resource)).map(mapper::toDomain);
    }

    private boolean resourceExists(ResourceReference resource) {
        String id = resource.resourceId();
        return switch (resource.resourceType()) {
            case FACILITY -> facilities.findById(id).isPresent();
            case ROOM -> rooms.findById(id).isPresent();
            case DOCTOR -> hasStaffType(id, StaffType.DOCTOR);
            case NURSE -> hasStaffType(id, StaffType.NURSE);
        };
    }

    private boolean hasStaffType(String staffId, StaffType type) {
        return staff.findById(staffId).filter(member -> member.getStaffType() == type).isPresent();
    }
}
