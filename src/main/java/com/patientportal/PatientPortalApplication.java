package com.patientportal;

import com.patientportal.infrastructure.initialization.DemoAccountInitializer;
import com.patientportal.infrastructure.initialization.DemoPatientInitializer;
import com.patientportal.infrastructure.initialization.DemoRecordsInitializer;
import com.patientportal.infrastructure.initialization.DemoResourceInitializer;
import com.patientportal.infrastructure.initialization.DemoStaffInitializer;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import java.util.Arrays;

@SpringBootApplication
public class PatientPortalApplication {

    public static void main(String[] args) {

        SpringApplication.run(
                PatientPortalApplication.class,
                args
        );
    }

    @Bean
    @Profile("dev")
    CommandLineRunner initializeAccounts(
            Environment environment,
            DemoPatientInitializer patientInitializer,
            DemoStaffInitializer staffInitializer,
            DemoResourceInitializer resourceInitializer,
            DemoRecordsInitializer recordsInitializer,
            DemoAccountInitializer accountInitializer
    ) {
        return args -> {
            if (!Arrays.asList(environment.getActiveProfiles()).contains("dev")) {
                return;
            }

            System.out.println("Initializing demo data...");

            patientInitializer.initialize();

            staffInitializer.initialize();

            resourceInitializer.initialize();

            recordsInitializer.initialize();

            accountInitializer.initialize();

            System.out.println("Demo data initialized.");
        };
    }
}
