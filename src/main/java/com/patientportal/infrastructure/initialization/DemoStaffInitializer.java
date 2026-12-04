package com.patientportal.infrastructure.initialization;

import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;

import org.springframework.stereotype.Component;

@Component
public class DemoStaffInitializer {

    private final StaffRepository staffRepository;

    public DemoStaffInitializer(
            StaffRepository staffRepository
    ) {
        this.staffRepository = staffRepository;
    }

    public void initialize() {

        Staff staff1 = new Staff(
                "S101",
                "John Mathew",
                "john@clinic.com",
                StaffType.OFFICE_STAFF
        );

        Staff staff2 = new Staff(
                "S102",
                "Admin User",
                "admin@clinic.com",
                StaffType.ADMINISTRATOR
        );

        saveIfNotExists(staff1);
        saveIfNotExists(staff2);
    }

    private void saveIfNotExists(Staff staff) {

        if (staffRepository.findById(
                staff.getStaffId()).isEmpty()) {

            staffRepository.save(staff);
        }
    }
}