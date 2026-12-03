package com.patientportal.domain.appointment.model;

import java.util.List;

public record ClinicalContext(
        Integer age,
        Boolean pregnant,
        List<String> chronicConditions,
        Boolean takingMedication,
        List<String> currentMedications,
        List<String> allergies
) {

    public ClinicalContext {

        if (age != null && age < 0) {
            throw new IllegalArgumentException(
                    "Age cannot be negative"
            );
        }

        chronicConditions = chronicConditions == null
                ? null : List.copyOf(chronicConditions);

        currentMedications = currentMedications == null
                ? null : List.copyOf(currentMedications);

        allergies = allergies == null
                ? null : List.copyOf(allergies);
    }
}