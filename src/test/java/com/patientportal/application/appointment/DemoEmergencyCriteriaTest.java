package com.patientportal.application.appointment;

import com.patientportal.domain.appointment.model.AppointmentIntake;
import com.patientportal.domain.appointment.model.VisitType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class DemoEmergencyCriteriaTest {
    private final DemoEmergencyCriteria criteria = new DemoEmergencyCriteria(true);

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            I have chest pain.|CHEST_PAIN
            No chest pain, but I have difficulty breathing.|BREATHING_DIFFICULTY
            No chest pain and now having trouble breathing.|BREATHING_DIFFICULTY
            I can’t breathe.|BREATHING_DIFFICULTY
            Maybe chest pain, I cannot tell.|CHEST_PAIN
            I am not sure if there is chest pain.|CHEST_PAIN
            Not sure there is no heavy bleeding.|SEVERE_BLEEDING
            She has slurred speech.|STROKE_SIGNS
            No relief from chest pain.|CHEST_PAIN
            Chest pain: no change since this morning.|CHEST_PAIN
            Denies chest pain. Reports heavy bleeding.|SEVERE_BLEEDING
            """)
    void matchesPositiveOrUncertainWarningReports(String text, String expected) {
        assertThat(criteria.match(intake(text, null))).contains(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"No chest pain or difficulty breathing.", "No fever, chest pain, or difficulty breathing.",
            "Not having any chest pain.", "I'm not short of breath.", "Denies chest pain and slurred speech.",
            "Chest pain: no.", "Heavy bleeding absent.", "Mild wrist soreness."})
    void leavesClearDenialsAndUnrelatedTextOnTheNormalPath(String text) {
        assertThat(criteria.match(intake(text, null))).isEmpty();
    }

    @Test
    void searchesBothFieldsIndependentlyAndCanBeDisabled() {
        assertThat(criteria.match(intake("No chest pain.", "Chest pain reported now."))).contains("CHEST_PAIN");
        assertThat(criteria.match(null)).isEmpty();
        assertThat(new DemoEmergencyCriteria(false).match(intake("Chest pain.", null))).isEmpty();
    }

    private static AppointmentIntake intake(String reason, String symptoms) {
        return new AppointmentIntake(VisitType.CONSULTATION, reason, symptoms, null);
    }
}
