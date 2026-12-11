package com.patientportal.infrastructure.persistence.postgres.staff.mapper;

import com.patientportal.domain.staff.model.Staff;
import com.patientportal.infrastructure.persistence.postgres.staff.entity.StaffJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class StaffMapper {

    public StaffJpaEntity toEntity(Staff staff) {

        return new StaffJpaEntity(
                staff.getStaffId(),
                staff.getFullName(),
                staff.getEmail(),
                staff.getStaffType(),
                staff.isActive(),
                staff.getSpecialization()
        );
    }

    public Staff toDomain(StaffJpaEntity entity) {

        Staff staff = new Staff(
                entity.getStaffId(),
                entity.getFullName(),
                entity.getEmail(),
                entity.getStaffType(),
                entity.getSpecialization()
        );

        if (!entity.isActive()) {
            staff.deactivate();
        }

        return staff;
    }
}
