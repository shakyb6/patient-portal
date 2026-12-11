package com.patientportal.application.patient;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.patient.exception.PatientAccessDeniedException;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserRole;
import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class PatientResourceCatalog {
    private final StaffRepository staff;
    private final FacilityRepository facilities;

    public PatientResourceCatalog(StaffRepository staff, FacilityRepository facilities) {
        this.staff = staff;
        this.facilities = facilities;
    }

    public List<Staff> doctors(AuthenticatedUser user) {
        requirePatient(user);
        return staff.findActiveByType(StaffType.DOCTOR).stream()
                .sorted(Comparator.comparing(Staff::getFullName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Staff::getStaffId))
                .toList();
    }

    public List<Facility> facilities(AuthenticatedUser user) {
        requirePatient(user);
        return facilities.findActive().stream()
                .sorted(Comparator.comparing(Facility::getName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Facility::getFacilityId))
                .toList();
    }

    private static void requirePatient(AuthenticatedUser user) {
        if (user == null || user.holderType() != AccountHolderType.PATIENT || !user.hasRole(UserRole.PATIENT)) {
            throw new PatientAccessDeniedException("Only patients can access appointment preferences");
        }
    }
}
