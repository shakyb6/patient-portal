package com.patientportal.infrastructure.persistence.postgres.staff.entity;

import com.patientportal.domain.staff.model.StaffType;
import jakarta.persistence.*;

@Entity
@Table(name = "staff")
public class StaffJpaEntity {

    @Id
    @Column(name = "staff_id")
    private String staffId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "staff_type", nullable = false)
    private StaffType staffType;

    @Column(nullable = false)
    private boolean active;

    protected StaffJpaEntity() {
    }

    public StaffJpaEntity(
            String staffId,
            String fullName,
            String email,
            StaffType staffType,
            boolean active
    ) {
        this.staffId = staffId;
        this.fullName = fullName;
        this.email = email;
        this.staffType = staffType;
        this.active = active;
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

    public boolean isActive() {
        return active;
    }
}