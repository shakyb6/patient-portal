package com.patientportal.domain.staff.repository;

import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;

import java.util.List;
import java.util.Optional;

public interface StaffRepository {

    Optional<Staff> findById(String staffId);

    Optional<Staff> findByEmail(String email);

    List<Staff> findActiveByType(StaffType type);

    void save(Staff staff);
}
