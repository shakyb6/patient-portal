package com.patientportal.domain.staff.model;

public class Staff {

    private final String staffId;
    private final String fullName;
    private final String email;
    private final StaffType staffType;

    private boolean active;

    public Staff(
            String staffId,
            String fullName,
            String email,
            StaffType staffType) {

        if (staffId == null || staffId.isBlank()
                || fullName == null || fullName.isBlank()
                || email == null || email.isBlank()
                || staffType == null) {
            throw new IllegalArgumentException(
                    "All staff details are required");
        }

        this.staffId = staffId;
        this.fullName = fullName;
        this.email = email.trim().toLowerCase();
        this.staffType = staffType;
        this.active = true;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        this.active = false;
    }

    public String getStaffId() {
        return staffId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public StaffType getStaffType() {
        return staffType;
    }
}