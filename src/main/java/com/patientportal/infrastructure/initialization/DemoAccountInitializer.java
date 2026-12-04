package com.patientportal.infrastructure.initialization;

import com.patientportal.application.identity.AccountProvisioningService;
import com.patientportal.domain.identity.repository.UserAccountRepository;

import org.springframework.stereotype.Component;

@Component
public class DemoAccountInitializer {

    private final AccountProvisioningService provisioningService;
    private final UserAccountRepository accountRepository;

    public DemoAccountInitializer(
            AccountProvisioningService provisioningService,
            UserAccountRepository accountRepository
    ) {
        this.provisioningService = provisioningService;
        this.accountRepository = accountRepository;
    }

    public void initialize() {

        if (accountRepository.findById("A101").isEmpty()) {

            provisioningService.createPatientAccount(
                    "A101",
                    "P101",
                    "asha@example.com",
                    "Patient@123"
            );
        }

        if (accountRepository.findById("A104").isEmpty()) {

            provisioningService.createPatientAccount(
                    "A104",
                    "P102",
                    "rahul@example.com",
                    "Rahul@123"
            );
        }

        if (accountRepository.findById("A102").isEmpty()) {

            provisioningService.createStaffAccount(
                    "A102",
                    "S101",
                    "john@clinic.com",
                    "Staff@123"
            );
        }

        if (accountRepository.findById("A103").isEmpty()) {

            provisioningService.createStaffAccount(
                    "A103",
                    "S102",
                    "admin@clinic.com",
                    "Admin@123"
            );
        }
    }
}