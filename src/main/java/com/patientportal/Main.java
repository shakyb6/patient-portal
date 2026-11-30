package com.patientportal;

import com.patientportal.application.identity.AccountProvisioningService;
import com.patientportal.config.AppConfig;
import com.patientportal.presentation.console.LoginConsole;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.Scanner;

public class Main {

    public static void main(String[] args) {

        try (var context =
                     new AnnotationConfigApplicationContext(AppConfig.class);
             Scanner scanner = new Scanner(System.in)) {

            AccountProvisioningService provisioningService =
                    context.getBean(AccountProvisioningService.class);

            // Demo accounts for local testing only.
            provisioningService.createPatientAccount(
                    "A101",
                    "P101",
                    "asha@example.com",
                    "Patient@123"
            );

            provisioningService.createStaffAccount(
                    "A102",
                    "S101",
                    "john@clinic.com",
                    "Staff@123"
            );

            provisioningService.createStaffAccount(
                    "A103",
                    "S102",
                    "admin@clinic.com",
                    "Admin@123"
            );

            LoginConsole loginConsole = new LoginConsole(
                    context.getBean(
                            com.patientportal.application.identity.AuthenticationService.class),
                    scanner
            );

            loginConsole.start();
        }
    }
}