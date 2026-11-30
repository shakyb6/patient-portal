package com.patientportal.config;

import com.patientportal.application.identity.*;
import com.patientportal.application.identity.port.PasswordHasher;
import com.patientportal.domain.identity.repository.UserAccountRepository;
import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.infrastructure.persistence.InMemoryPatientRepository;
import com.patientportal.infrastructure.persistence.InMemoryUserAccountRepository;
import com.patientportal.infrastructure.persistence.memory.*;
import com.patientportal.infrastructure.security.BCryptPasswordHasher;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    @Bean
    public PatientRepository patientRepository() {
        return new InMemoryPatientRepository();
    }

    @Bean
    public StaffRepository staffRepository() {
        return new InMemoryStaffRepository();
    }

    @Bean
    public UserAccountRepository userAccountRepository() {
        return new InMemoryUserAccountRepository();
    }

    @Bean
    public PasswordHasher passwordHasher() {
        return new BCryptPasswordHasher();
    }

    @Bean
    public AccountProvisioningService accountProvisioningService(
            PatientRepository patientRepository,
            StaffRepository staffRepository,
            UserAccountRepository accountRepository,
            PasswordHasher passwordHasher) {

        return new AccountProvisioningService(
                patientRepository,
                staffRepository,
                accountRepository,
                passwordHasher
        );
    }

    @Bean
    public AuthenticationService authenticationService(
            UserAccountRepository accountRepository,
            PatientRepository patientRepository,
            StaffRepository staffRepository,
            PasswordHasher passwordHasher) {

        return new AuthenticationService(
                accountRepository,
                patientRepository,
                staffRepository,
                passwordHasher
        );
    }
}