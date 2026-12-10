package com.patientportal.domain.records.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

public record Bill(String billId, String patientId, String reference, LocalDate issuedOn,
                   String description, BigDecimal amountDue, String currency) {
    public Bill {
        Objects.requireNonNull(billId, "Bill ID is required");
        Objects.requireNonNull(patientId, "Patient ID is required");
        if (reference == null || reference.isBlank() || description == null || description.isBlank()) {
            throw new IllegalArgumentException("Bill reference and description are required");
        }
        Objects.requireNonNull(issuedOn, "Bill issue date is required");
        Objects.requireNonNull(amountDue, "Amount due is required");
        amountDue = amountDue.setScale(2, RoundingMode.UNNECESSARY);
        if (amountDue.signum() < 0 || amountDue.precision() > 19) {
            throw new IllegalArgumentException("Amount due is out of range");
        }
        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("A three-letter currency code is required");
        }
    }
}
