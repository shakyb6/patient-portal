package com.patientportal.application.identity;

import com.patientportal.application.identity.port.PasswordHasher;
import com.patientportal.domain.identity.model.*;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
public class AccountProvisioningService {

    private final PatientRepository patientRepository;
    private final StaffRepository staffRepository;
    private final UserAccountRepository accountRepository;
    private final PasswordHasher passwordHasher;

    public AccountProvisioningService(
            PatientRepository patientRepository,
            StaffRepository staffRepository,
            UserAccountRepository accountRepository,
            PasswordHasher passwordHasher) {

        this.patientRepository = patientRepository;
        this.staffRepository = staffRepository;
        this.accountRepository = accountRepository;
        this.passwordHasher = passwordHasher;
    }

    public UserAccount createPatientAccount(
            String accountId,
            String patientId,
            String email,
            String rawPassword) {

        var patient = patientRepository.findById(patientId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Patient does not exist"));

        if (!patient.getEmail().equalsIgnoreCase(email.trim())) {
            throw new IllegalArgumentException(
                    "Email does not match the patient's registered email");
        }

        validateNoExistingAccount(accountId, patientId, email);

        String passwordHash = passwordHasher.hash(rawPassword);

        UserAccount account = new UserAccount(
                accountId,
                AccountHolderType.PATIENT,
                patientId,
                email,
                passwordHash,
                Set.of(UserRole.PATIENT)
        );

        accountRepository.save(account);
        return account;
    }

    public UserAccount createStaffAccount(
            String accountId,
            String staffId,
            String email,
            String rawPassword) {

        Staff staff = staffRepository.findById(staffId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Staff member does not exist"));

        if (!staff.isActive()) {
            throw new IllegalArgumentException("Staff member is inactive");
        }

        if (!staff.getEmail().equalsIgnoreCase(email.trim())) {
            throw new IllegalArgumentException(
                    "Email does not match the staff record");
        }

        UserRole role = switch (staff.getStaffType()) {
            case OFFICE_STAFF -> UserRole.OFFICE_STAFF;
            case ADMINISTRATOR -> UserRole.ADMIN;
            case DOCTOR, NURSE -> throw new IllegalArgumentException(
                    "Portal login is not enabled for this staff type yet");
        };

        validateNoExistingAccount(accountId, staffId, email);

        String passwordHash = passwordHasher.hash(rawPassword);

        UserAccount account = new UserAccount(
                accountId,
                AccountHolderType.STAFF,
                staffId,
                email,
                passwordHash,
                Set.of(role)
        );

        accountRepository.save(account);
        return account;
    }

    private void validateNoExistingAccount(
            String accountId,
            String holderId,
            String email
    ) {

        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException(
                    "Account ID is required");
        }

        if (accountRepository.findById(accountId).isPresent()) {
            throw new IllegalArgumentException(
                    "Account ID already exists");
        }

        if (accountRepository.findByHolder(holderId).isPresent()) {
            throw new IllegalArgumentException(
                    "This person already has a portal account");
        }

        if (accountRepository.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException(
                    "Email is already associated with an account");
        }
    }
}