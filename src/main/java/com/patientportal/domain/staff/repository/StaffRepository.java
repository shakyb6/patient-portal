package com.patientportal.domain.staff.repository;

import com.patientportal.domain.staff.model.Staff;

import java.util.Optional;

public interface StaffRepository {

    Optional<Staff> findById(String staffId);

    Optional<Staff> findByEmail(String email);

    void save(Staff staff);
}