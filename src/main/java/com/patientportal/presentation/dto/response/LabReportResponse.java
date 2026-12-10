package com.patientportal.presentation.dto.response;

import com.patientportal.domain.records.model.LabReport;

import java.time.LocalDate;

public record LabReportResponse(String reportId, String reference, String title, LocalDate reportedOn, String resultText) {
    public static LabReportResponse from(LabReport report) {
        return new LabReportResponse(report.reportId(), report.reference(), report.title(), report.reportedOn(), report.resultText());
    }

    public record Summary(String reportId, String reference, String title, LocalDate reportedOn) {
        public static Summary from(LabReport report) {
            return new Summary(report.reportId(), report.reference(), report.title(), report.reportedOn());
        }
    }
}
