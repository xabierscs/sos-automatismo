package com.inditex.sos.donations;

import java.time.Instant;

public record DonationCancellationRecord(
        String orderId,
        String storeId,
        String marketIso,
        String donationType,
        String donationStatus,
        String donationCreatedDate,
        String donationUpdatedDate,
        String operationStatus,
        Integer cancellationHttpStatus,
        String creditId,
        String creditStatus,
        String message,
        String executionId,
        Instant requestedAt,
        Instant cancellationAcceptedAt,
        Instant creditFoundAt,
        Instant creditVerifiedAt,
        Instant lastCreditCheckAt,
        Instant updatedAt) {

    public boolean reviewRequired() {
        return "REVIEW_REQUIRED".equals(operationStatus) && creditId != null && !creditId.isBlank();
    }
}
