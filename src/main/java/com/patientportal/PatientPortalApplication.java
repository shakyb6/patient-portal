
package com.patientportal;

import com.patientportal.application.identity.AccountProvisioningService;
import com.patientportal.presentation.console.LoginConsole;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;

@SpringBootApplication
public class PatientPortalApplication {

    public static void main(String[] args) {
        SpringApplication.run(PatientPortalApplication.class, args);
    }

    @Bean
    @Order(1)
    CommandLineRunner initializeAccounts(
            AccountProvisioningService provisioningService) {

        return args -> {
            System.out.println("Initializing demo accounts...");

            provisioningService.createPatientAccount(
                    "A101", "P101",
                    "asha@example.com", "Patient@123"
            );

            provisioningService.createStaffAccount(
                    "A102", "S101",
                    "john@clinic.com", "Staff@123"
            );

            provisioningService.createStaffAccount(
                    "A103", "S102",
                    "admin@clinic.com", "Admin@123"
            );

            System.out.println("Demo accounts initialized.");
        };
    }

    @Bean
    @Order(2)
    CommandLineRunner startConsole(LoginConsole loginConsole) {
        return args -> loginConsole.start();
    }
}
