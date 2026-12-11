package com.patientportal.domain.staff.model;

public class Staff {

    private final String staffId;
    private final String fullName;
    private final String email;
    private final StaffType staffType;

    private boolean active;
    private String specialization;

    public Staff(
            String staffId,
            String fullName,
            String email,
            StaffType staffType) {
        this(staffId, fullName, email, staffType, null);
    }

    public Staff(String staffId, String fullName, String email, StaffType staffType, String specialization) {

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
        this.specialization = normalizeSpecialization(specialization);
    }

    public String getSpecialization() {
        return specialization;
    }

    public boolean fillMissingSpecialization(String value) {
        String normalized = normalizeSpecialization(value);
        if (specialization != null || normalized == null) {
            return false;
        }
        specialization = normalized;
        return true;
    }

    private static String normalizeSpecialization(String value) {
        return value == null || value.isBlank() ? null : value.strip();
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
