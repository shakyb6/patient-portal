package com.patientportal.application.appointment;

import com.patientportal.application.appointment.exception.AppointmentAccessDeniedException;
import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentStatus;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserRole;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class StaffAppointmentAccess {
    private final UserAccountRepository accounts;

    public StaffAppointmentAccess(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    void requireStaff(AuthenticatedUser user) {
        if (user != null && user.holderType() == AccountHolderType.STAFF && accounts.findById(user.accountId())
                .filter(account -> account.canLogin() && account.getHolderType() == AccountHolderType.STAFF
                        && account.getHolderId().equals(user.holderId())
                        && ((user.hasRole(UserRole.OFFICE_STAFF) && account.hasRole(UserRole.OFFICE_STAFF))
                        || (user.hasRole(UserRole.ADMIN) && account.hasRole(UserRole.ADMIN))))
                .isPresent()) {
            return;
        }
        throw new AppointmentAccessDeniedException("An active office staff or administrator account is required");
    }

    static Appointment visibleAppointment(Optional<Appointment> candidate) {
        return candidate.filter(appointment -> appointment.getSubmittedAt() != null
                        && appointment.getStatus() != AppointmentStatus.DRAFT)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found"));
    }
}
