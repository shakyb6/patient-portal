package com.patientportal.domain.records.model;

import java.time.Instant;
import java.util.Objects;

public record InsurancePolicy(
        String insuranceId, String patientId, String insurerName, String memberNumber, String groupNumber,
        Status status, Instant submittedAt, String reviewedByStaffId, Instant reviewedAt, String rejectionReason
) {
    public static final int INSURER_NAME_LIMIT = 120;
    public static final int IDENTIFIER_LIMIT = 64;
    public static final int REJECTION_REASON_LIMIT = 250;

    public enum Status {
        PENDING_REVIEW, VERIFIED, REJECTED
    }

    public InsurancePolicy {
        Objects.requireNonNull(insuranceId, "Insurance ID is required");
        Objects.requireNonNull(patientId, "Patient ID is required");
        insurerName = requiredText(insurerName, INSURER_NAME_LIMIT, "Insurer name");
        memberNumber = requiredText(memberNumber, IDENTIFIER_LIMIT, "Member number");
        groupNumber = groupNumber == null ? null : requiredText(groupNumber, IDENTIFIER_LIMIT, "Group number");
        Objects.requireNonNull(status, "Insurance status is required");
        Objects.requireNonNull(submittedAt, "Submission time is required");

        if (status == Status.PENDING_REVIEW) {
            if (reviewedByStaffId != null || reviewedAt != null) {
                throw new IllegalArgumentException("Pending insurance has no review details");
            }
        } else if (reviewedByStaffId == null || reviewedByStaffId.isBlank()
                || reviewedAt == null || reviewedAt.isBefore(submittedAt)) {
            throw new IllegalArgumentException("A reviewer and valid decision time are required");
        }
        if (status == Status.REJECTED) {
            rejectionReason = requiredText(rejectionReason, REJECTION_REASON_LIMIT, "Rejection reason");
        } else if (rejectionReason != null) {
            throw new IllegalArgumentException("A rejection reason is allowed only for a rejected submission");
        }
    }

    public static InsurancePolicy submit(String id, String patientId, String insurerName, String memberNumber,
                                         String groupNumber, Instant submittedAt) {
        return new InsurancePolicy(id, patientId, insurerName, memberNumber, groupNumber, Status.PENDING_REVIEW,
                submittedAt, null, null, null);
    }

    public InsurancePolicy review(Status decision, String staffId, Instant decisionTime, String reason) {
        if (status != Status.PENDING_REVIEW) {
            throw new InsuranceReviewConflictException();
        }
        if (decision != Status.VERIFIED && decision != Status.REJECTED) {
            throw new IllegalArgumentException("A final insurance decision is required");
        }
        return new InsurancePolicy(insuranceId, patientId, insurerName, memberNumber, groupNumber,
                decision, submittedAt, staffId, decisionTime, reason);
    }

    private static String requiredText(String value, int limit, String field) {
        if (value == null || value.isBlank() || value.strip().length() > limit) {
            throw new IllegalArgumentException(field + " is required and must be at most " + limit + " characters");
        }
        return value.strip();
    }

    public static final class InsuranceReviewConflictException extends IllegalStateException {
        public InsuranceReviewConflictException() {
            super("Insurance submission has already been reviewed");
        }
    }
}
