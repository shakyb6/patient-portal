package com.patientportal.presentation.dto.response;

import com.patientportal.domain.records.model.Bill;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BillResponse(String billId, String reference, LocalDate issuedOn, String description,
                           BigDecimal amountDue, String currency) {
    public static BillResponse from(Bill bill) {
        return new BillResponse(bill.billId(), bill.reference(), bill.issuedOn(), bill.description(),
                bill.amountDue(), bill.currency());
    }
}
