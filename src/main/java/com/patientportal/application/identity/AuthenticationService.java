package com.patientportal.application.identity;

import com.patientportal.application.identity.port.PasswordHasher;
import com.patientportal.domain.identity.model.*;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.staff.repository.StaffRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AuthenticationService {

    private final UserAccountRepository accountRepository;
    private final PatientRepository patientRepository;
    private final StaffRepository staffRepository;
    private final PasswordHasher passwordHasher;

    public AuthenticationService(
            UserAccountRepository accountRepository,
            PatientRepository patientRepository,
            StaffRepository staffRepository,
            PasswordHasher passwordHasher) {

        this.accountRepository = accountRepository;
        this.patientRepository = patientRepository;
        this.staffRepository = staffRepository;
        this.passwordHasher = passwordHasher;
    }

    public Optional<AuthenticatedUser> login(
            String email,
            String rawPassword) {

        if (email == null || email.isBlank()
                || rawPassword == null || rawPassword.isBlank()) {
            return Optional.empty();
        }

        var account = accountRepository.findByEmail(email.trim());

        if (account.isEmpty()) {
            return Optional.empty();
        }

        UserAccount userAccount = account.get();

        if (!userAccount.canLogin()) {
            return Optional.empty();
        }

        if (!passwordHasher.matches(
                rawPassword,
                userAccount.getPasswordHash())) {
            return Optional.empty();
        }

        return eligiblePrincipal(userAccount);
    }

    public Optional<AuthenticatedUser> resolveAccount(String accountId) {
        return accountRepository.findById(accountId)
                .filter(UserAccount::canLogin)
                .flatMap(this::eligiblePrincipal);
    }

    private Optional<AuthenticatedUser> eligiblePrincipal(UserAccount userAccount) {
        if (!isHolderEligible(userAccount)) {
            return Optional.empty();
        }

        return Optional.of(new AuthenticatedUser(
                userAccount.getAccountId(),
                userAccount.getHolderType(),
                userAccount.getHolderId(),
                userAccount.getRoles()
        ));
    }

    private boolean isHolderEligible(UserAccount account) {

        if (account.getHolderType() == AccountHolderType.PATIENT) {
            return patientRepository
                    .findById(account.getHolderId())
                    .isPresent();
        }

        return staffRepository
                .findById(account.getHolderId())
                .filter(staff -> staff.isActive())
                .isPresent();
    }
}
