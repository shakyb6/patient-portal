package com.patientportal.application.records;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.domain.records.model.Bill;
import com.patientportal.domain.records.model.LabReport;
import com.patientportal.domain.records.repository.BillRepository;
import com.patientportal.domain.records.repository.LabReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class PatientRecordsService {
    private final BillRepository bills;
    private final LabReportRepository reports;

    public PatientRecordsService(BillRepository bills, LabReportRepository reports) {
        this.bills = bills;
        this.reports = reports;
    }

    public List<Bill> listBills(AuthenticatedUser user) {
        return bills.findByPatientId(RecordsAccess.patientId(user));
    }

    public Bill getBill(AuthenticatedUser user, String id) {
        return bills.findByIdAndPatientId(id, RecordsAccess.patientId(user))
                .orElseThrow(PatientRecordNotFoundException::new);
    }

    public List<LabReport> listReports(AuthenticatedUser user) {
        return reports.findByPatientId(RecordsAccess.patientId(user));
    }

    public LabReport getReport(AuthenticatedUser user, String id) {
        return reports.findByIdAndPatientId(id, RecordsAccess.patientId(user))
                .orElseThrow(PatientRecordNotFoundException::new);
    }
}
