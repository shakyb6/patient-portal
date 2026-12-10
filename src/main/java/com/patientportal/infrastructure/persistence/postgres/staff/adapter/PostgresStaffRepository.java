package com.patientportal.infrastructure.persistence.postgres.staff.adapter;

import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.infrastructure.persistence.postgres.staff.mapper.StaffMapper;
import com.patientportal.infrastructure.persistence.postgres.staff.repository.StaffJpaRepository;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class PostgresStaffRepository implements StaffRepository {

    private final StaffJpaRepository jpaRepository;
    private final StaffMapper mapper;

    public PostgresStaffRepository(
            StaffJpaRepository jpaRepository,
            StaffMapper mapper
    ) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public Optional<Staff> findById(String staffId) {

        return jpaRepository.findById(staffId)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<Staff> findByEmail(String email) {

        if (email == null || email.isBlank()) {
            return Optional.empty();
        }

        return jpaRepository
                .findByEmailIgnoreCase(email.trim())
                .map(mapper::toDomain);
    }

    @Override
    public List<Staff> findActiveByType(StaffType type) {
        return jpaRepository.findByStaffTypeAndActiveTrue(type).stream().map(mapper::toDomain).toList();
    }

    @Override
    public void save(Staff staff) {

        jpaRepository.save(mapper.toEntity(staff));
    }
}
