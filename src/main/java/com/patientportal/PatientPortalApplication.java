package com.patientportal;

import com.patientportal.infrastructure.initialization.DemoAccountInitializer;
import com.patientportal.infrastructure.initialization.DemoPatientInitializer;
import com.patientportal.infrastructure.initialization.DemoStaffInitializer;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

@SpringBootApplication
public class PatientPortalApplication {

    public static void main(String[] args) {

        SpringApplication.run(
                PatientPortalApplication.class,
                args
        );
    }

    @Bean
    CommandLineRunner initializeAccounts(
            DemoPatientInitializer patientInitializer,
            DemoStaffInitializer staffInitializer,
            DemoAccountInitializer accountInitializer
    ) {
        return args -> {

            System.out.println("Initializing demo data...");

            patientInitializer.initialize();

            staffInitializer.initialize();

            accountInitializer.initialize();

            System.out.println("Demo data initialized.");
        };
    }
}