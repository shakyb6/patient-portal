package com.patientportal.application.records;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.patient.exception.PatientAccessDeniedException;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserRole;

final class RecordsAccess {
    private RecordsAccess() {
    }

    static String patientId(AuthenticatedUser user) {
        if (user == null || user.holderType() != AccountHolderType.PATIENT || !user.hasRole(UserRole.PATIENT)) {
            throw new PatientAccessDeniedException("Only patients can access their records");
        }
        return user.holderId();
    }

    static String officeStaffId(AuthenticatedUser user) {
        if (user == null || user.holderType() != AccountHolderType.STAFF || !user.hasRole(UserRole.OFFICE_STAFF)) {
            throw new PatientAccessDeniedException("Office staff access is required to review insurance");
        }
        return user.holderId();
    }
}
