package com.patientportal.domain.records.model;

import java.time.LocalDate;
import java.util.Objects;

public record LabReport(String reportId, String patientId, String reference, String title,
                        LocalDate reportedOn, String resultText) {
    public LabReport {
        Objects.requireNonNull(reportId, "Report ID is required");
        Objects.requireNonNull(patientId, "Patient ID is required");
        Objects.requireNonNull(reportedOn, "Report date is required");
        if (reference == null || reference.isBlank() || title == null || title.isBlank()
                || resultText == null || resultText.isBlank()) {
            throw new IllegalArgumentException("Lab report reference, title, and result text are required");
        }
    }
}
