package com.patientportal.presentation.console;

import com.patientportal.application.identity.AuthenticatedUser;

import java.util.Scanner;

public class PatientMenu {

    private final Scanner scanner;
    private final AuthenticatedUser user;

    public PatientMenu(Scanner scanner, AuthenticatedUser user) {
        this.scanner = scanner;
        this.user = user;
    }

    public void show() {

        System.out.println("\n===== PATIENT DASHBOARD =====");
        System.out.println("Welcome, " + user.holderId());

        boolean running = true;

        while (running) {
            System.out.println("\n1. View Profile");
            System.out.println("2. Request Appointment");
            System.out.println("3. View Appointments");
            System.out.println("4. Update Insurance");
            System.out.println("5. View Bills");
            System.out.println("6. View Lab Reports");
            System.out.println("0. Logout");

            System.out.print("Choose option: ");
            String choice = scanner.nextLine();

            switch (choice) {
                case "1" -> System.out.println("Profile feature coming next.");
                case "2" -> System.out.println("Appointment feature coming next.");
                case "3" -> System.out.println("Appointment history coming next.");
                case "4" -> System.out.println("Insurance feature coming next.");
                case "5" -> System.out.println("Bill viewing coming next.");
                case "6" -> System.out.println("Lab report viewing coming next.");
                case "0" -> running = false;
                default -> System.out.println("Invalid option.");
            }
        }

        System.out.println("Patient logged out.");
    }
}