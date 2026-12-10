package com.patientportal.infrastructure.persistence.postgres.resource.adapter;

import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.infrastructure.persistence.postgres.resource.mapper.FacilityMapper;
import com.patientportal.infrastructure.persistence.postgres.resource.repository.FacilityJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class PostgresFacilityRepository implements FacilityRepository {
    private final FacilityJpaRepository jpaRepository;
    private final FacilityMapper mapper;

    public PostgresFacilityRepository(FacilityJpaRepository jpaRepository, FacilityMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void save(Facility facility) {
        Objects.requireNonNull(facility, "Facility is required");
        var existing = jpaRepository.findById(facility.getFacilityId());
        if (existing.isPresent()) {
            mapper.updateEntity(facility, existing.get());
            return;
        }
        jpaRepository.save(mapper.toNewEntity(facility));
    }

    @Override
    public Optional<Facility> findById(String facilityId) {
        return jpaRepository.findById(facilityId).map(mapper::toDomain);
    }

    @Override
    public List<Facility> findActive() {
        return jpaRepository.findByActiveTrue().stream().map(mapper::toDomain).toList();
    }
}
