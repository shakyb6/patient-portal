package com.patientportal.infrastructure.persistence.postgres.resource.mapper;

import com.patientportal.domain.resource.model.Facility;
import com.patientportal.infrastructure.persistence.postgres.resource.entity.FacilityJpaEntity;
import org.springframework.stereotype.Component;

@Component
public class FacilityMapper {
    public Facility toDomain(FacilityJpaEntity entity) {
        return Facility.restore(entity.getFacilityId(), entity.getName(), entity.isActive());
    }

    public FacilityJpaEntity toNewEntity(Facility facility) {
        return new FacilityJpaEntity(facility.getFacilityId(), facility.getName(), facility.isActive());
    }

    public void updateEntity(Facility facility, FacilityJpaEntity entity) {
        if (!entity.getName().equals(facility.getName())) {
            throw new IllegalArgumentException("Facility name cannot be changed");
        }
        if (!entity.isActive() && facility.isActive()) {
            throw new IllegalArgumentException("A deactivated facility cannot be reactivated");
        }
        if (!facility.isActive()) {
            entity.deactivate();
        }
    }
}
