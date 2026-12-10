package com.patientportal.domain.records;

import com.patientportal.domain.records.model.InsurancePolicy;
import com.patientportal.domain.records.model.InsurancePolicy.InsuranceReviewConflictException;
import com.patientportal.domain.records.model.InsurancePolicy.Status;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InsurancePolicyTest {
    private static final Instant SUBMITTED = Instant.parse("2026-01-05T09:00:00Z");
    private final InsurancePolicy pending = InsurancePolicy.submit("insurance", "patient", " Test insurer ",
            " 00015 ", " 0002 ", SUBMITTED);

    @Test
    void verificationKeepsTheOriginalSubmissionAndRecordsTheReviewer() {
        var verified = pending.review(Status.VERIFIED, "office-staff", SUBMITTED.plusSeconds(10), null);

        assertThat(pending.status()).isEqualTo(Status.PENDING_REVIEW);
        assertThat(pending.reviewedAt()).isNull();
        assertThat(verified.insurerName()).isEqualTo("Test insurer");
        assertThat(verified.memberNumber()).isEqualTo("00015");
        assertThat(verified.groupNumber()).isEqualTo("0002");
        assertThat(verified.reviewedByStaffId()).isEqualTo("office-staff");
        assertThat(verified.reviewedAt()).isEqualTo(SUBMITTED.plusSeconds(10));
        assertThatThrownBy(() -> verified.review(Status.REJECTED, "other-staff", SUBMITTED.plusSeconds(20), "Reason"))
                .isInstanceOf(InsuranceReviewConflictException.class);
    }

    @Test
    void enforcesValidDecisionMetadata() {
        assertThat(pending.review(Status.REJECTED, "staff", SUBMITTED, " Not found ").rejectionReason())
                .isEqualTo("Not found");
        assertThatThrownBy(() -> pending.review(Status.REJECTED, "staff", SUBMITTED, " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> pending.review(Status.VERIFIED, "staff", SUBMITTED, "Unexpected reason"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> pending.review(Status.VERIFIED, "staff", SUBMITTED.minusSeconds(1), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> pending.review(Status.PENDING_REVIEW, "staff", SUBMITTED, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
