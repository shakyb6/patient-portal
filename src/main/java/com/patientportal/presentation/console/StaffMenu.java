package com.patientportal.presentation.console;

import com.patientportal.application.identity.AuthenticatedUser;

import java.util.Scanner;

public class StaffMenu {

    private final Scanner scanner;
    private final AuthenticatedUser user;

    public StaffMenu(Scanner scanner, AuthenticatedUser user) {
        this.scanner = scanner;
        this.user = user;
    }

    public void show() {

        System.out.println("\n===== STAFF DASHBOARD =====");
        System.out.println("Welcome, " + user.holderId());

        boolean running = true;

        while (running) {
            System.out.println("\n1. View Referred Requests");
            System.out.println("2. View Pending Insurance Changes");
            System.out.println("3. Verify Insurance");
            System.out.println("4. Manage Appointment Reminders");
            System.out.println("0. Logout");

            System.out.print("Choose option: ");
            String choice = scanner.nextLine();

            switch (choice) {
                case "1" -> System.out.println("Referral feature coming next.");
                case "2" -> System.out.println("Pending insurance feature coming next.");
                case "3" -> System.out.println("Insurance verification coming next.");
                case "4" -> System.out.println("Reminder feature coming next.");
                case "0" -> running = false;
                default -> System.out.println("Invalid option.");
            }
        }

        System.out.println("Staff logged out.");
    }
}