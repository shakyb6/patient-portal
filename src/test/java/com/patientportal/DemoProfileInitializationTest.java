package com.patientportal;

import com.patientportal.infrastructure.initialization.DemoAccountInitializer;
import com.patientportal.infrastructure.initialization.DemoPatientInitializer;
import com.patientportal.infrastructure.initialization.DemoResourceInitializer;
import com.patientportal.infrastructure.initialization.DemoRecordsInitializer;
import com.patientportal.infrastructure.initialization.DemoStaffInitializer;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class DemoProfileInitializationTest {
    private final PatientPortalApplication application = new PatientPortalApplication();
    private final MockEnvironment environment = new MockEnvironment();
    private final DemoPatientInitializer patients = mock(DemoPatientInitializer.class);
    private final DemoStaffInitializer staff = mock(DemoStaffInitializer.class);
    private final DemoResourceInitializer resources = mock(DemoResourceInitializer.class);
    private final DemoRecordsInitializer records = mock(DemoRecordsInitializer.class);
    private final DemoAccountInitializer accounts = mock(DemoAccountInitializer.class);

    @Test
    void noActiveProfileDoesNotSeedDemoData() throws Exception {
        runInitializer();
        verifyNoInteractions(patients, staff, resources, records, accounts);
    }

    @Test
    void productionProfileDoesNotSeedDemoData() throws Exception {
        environment.setActiveProfiles("prod");

        runInitializer();
        verifyNoInteractions(patients, staff, resources, records, accounts);
    }

    @Test
    void fallbackDevProfileDoesNotSeedDemoData() throws Exception {
        environment.setDefaultProfiles("dev");

        runInitializer();
        verifyNoInteractions(patients, staff, resources, records, accounts);
    }

    @Test
    void activeDevProfileSeedsDemoData() throws Exception {
        environment.setActiveProfiles("dev");

        runInitializer();
        verify(patients).initialize();
        verify(staff).initialize();
        verify(resources).initialize();
        verify(records).initialize();
        verify(accounts).initialize();
    }

    private void runInitializer() throws Exception {
        application.initializeAccounts(environment, patients, staff, resources, records, accounts).run();
    }
}
