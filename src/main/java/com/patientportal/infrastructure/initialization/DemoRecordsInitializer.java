package com.patientportal.infrastructure.initialization;

import com.patientportal.domain.patient.repository.PatientRepository;
import com.patientportal.domain.records.model.Bill;
import com.patientportal.domain.records.model.InsurancePolicy;
import com.patientportal.domain.records.model.LabReport;
import com.patientportal.domain.records.repository.BillRepository;
import com.patientportal.domain.records.repository.InsurancePolicyRepository;
import com.patientportal.domain.records.repository.LabReportRepository;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Component
@Profile("dev")
public class DemoRecordsInitializer {
    private static final Instant SUBMITTED_AT = Instant.parse("2026-01-05T09:00:00Z");
    private static final LocalDate RECORD_DATE = LocalDate.of(2026, 1, 5);
    private static final String DEMO_REVIEWER = "S101";

    private final PatientRepository patients;
    private final StaffRepository staff;
    private final InsurancePolicyRepository policies;
    private final BillRepository bills;
    private final LabReportRepository reports;

    public DemoRecordsInitializer(PatientRepository patients, StaffRepository staff, InsurancePolicyRepository policies,
                                  BillRepository bills, LabReportRepository reports) {
        this.patients = patients;
        this.staff = staff;
        this.policies = policies;
        this.bills = bills;
        this.reports = reports;
    }

    @Transactional
    public void initialize() {
        boolean demoReviewerPresent = staff.findById(DEMO_REVIEWER)
                .filter(member -> member.isActive() && member.getStaffType() == StaffType.OFFICE_STAFF
                        && member.getEmail().equalsIgnoreCase("john@clinic.com"))
                .isPresent();

        if (isDemoPatient("P101", "asha@example.com")) {
            seedPatientRecords("P101", "000101");
            if (demoReviewerPresent) {
                addIfMissing(InsurancePolicy.submit("demo-insurance-verified-P101", "P101",
                        "Demo Health Plan", "000100", "DEMO-GROUP", SUBMITTED_AT.minusSeconds(3600))
                        .review(InsurancePolicy.Status.VERIFIED, DEMO_REVIEWER, SUBMITTED_AT, null));
            }
        }
        if (isDemoPatient("P102", "rahul@example.com")) {
            seedPatientRecords("P102", "000102");
            if (demoReviewerPresent) {
                addIfMissing(InsurancePolicy.submit("demo-insurance-rejected-P102", "P102",
                        "Demo Health Plan", "000099", null, SUBMITTED_AT.minusSeconds(3600))
                        .review(InsurancePolicy.Status.REJECTED, DEMO_REVIEWER, SUBMITTED_AT,
                                "The demo insurer did not recognize the member number."));
            }
        }
    }

    private boolean isDemoPatient(String id, String email) {
        return patients.findById(id).filter(patient -> patient.getEmail().equalsIgnoreCase(email)).isPresent();
    }

    private void seedPatientRecords(String patientId, String memberNumber) {
        addIfMissing(InsurancePolicy.submit("demo-insurance-pending-" + patientId, patientId, "Demo Health Plan",
                memberNumber, null, SUBMITTED_AT));
        String billId = "demo-bill-" + patientId;
        if (!bills.existsById(billId)) {
            bills.add(new Bill(billId, patientId, "DEMO-BILL-" + patientId, RECORD_DATE,
                    "Synthetic clinic visit", new BigDecimal("750.00"), "INR"));
        }
        String reportId = "demo-lab-" + patientId;
        if (!reports.existsById(reportId)) {
            reports.add(new LabReport(reportId, patientId, "DEMO-LAB-" + patientId, "Synthetic lab report",
                    RECORD_DATE, "Synthetic lab result for a demonstration record."));
        }
    }

    private void addIfMissing(InsurancePolicy policy) {
        if (policies.findById(policy.insuranceId()).isEmpty()) {
            policies.add(policy);
        }
    }
}
