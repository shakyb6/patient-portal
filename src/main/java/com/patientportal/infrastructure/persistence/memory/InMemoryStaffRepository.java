package com.patientportal.infrastructure.persistence.memory;

import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryStaffRepository implements StaffRepository {

    private final Map<String, Staff> staffMembers = new HashMap<>();

    public InMemoryStaffRepository() {
        save(new Staff(
                "S101",
                "John Mathew",
                "john@clinic.com",
                com.patientportal.domain.staff.model.StaffType.OFFICE_STAFF
        ));

        save(new Staff(
                "S102",
                "Admin User",
                "admin@clinic.com",
                com.patientportal.domain.staff.model.StaffType.ADMINISTRATOR
        ));
    }

    @Override
    public Optional<Staff> findById(String staffId) {
        return Optional.ofNullable(staffMembers.get(staffId));
    }

    @Override
    public Optional<Staff> findByEmail(String email) {
        return staffMembers.values()
                .stream()
                .filter(staff ->
                        staff.getEmail().equalsIgnoreCase(email.trim()))
                .findFirst();
    }

    @Override
    public List<Staff> findActiveByType(StaffType type) {
        return staffMembers.values().stream()
                .filter(member -> member.isActive() && member.getStaffType() == type)
                .toList();
    }

    @Override
    public void save(Staff staff) {
        staffMembers.put(staff.getStaffId(), staff);
    }
}
