package com.patientportal.presentation.console;

import com.patientportal.application.identity.AuthenticationService;
import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.domain.identity.model.UserRole;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Scanner;

@Component
public class LoginConsole {

    private final AuthenticationService authenticationService;
    private final Scanner scanner;

    public LoginConsole(
            AuthenticationService authenticationService,
            Scanner scanner) {

        this.authenticationService = authenticationService;
        this.scanner = scanner;
    }

    public void start() {

        System.out.println("================================");
        System.out.println("       PATIENT PORTAL");
        System.out.println("================================");

        System.out.print("Email: ");
        String email = scanner.nextLine();

        System.out.print("Password: ");
        String password = scanner.nextLine();

        Optional<AuthenticatedUser> result =
                authenticationService.login(email, password);

        if (result.isEmpty()) {
            System.out.println("Invalid login credentials or inactive account.");
            return;
        }

        AuthenticatedUser user = result.get();

        System.out.println("\nLogin successful.");

        if (user.hasRole(UserRole.PATIENT)) {
            new PatientMenu(scanner, user).show();
        } else if (user.hasRole(UserRole.OFFICE_STAFF)
                || user.hasRole(UserRole.ADMIN)) {
            new StaffMenu(scanner, user).show();
        } else {
            System.out.println("You do not have permission to access this portal.");
        }
    }
}