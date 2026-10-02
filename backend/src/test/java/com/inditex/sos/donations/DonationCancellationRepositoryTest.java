package com.inditex.sos.donations;

import static org.assertj.core.api.Assertions.assertThat;

import com.inditex.sos.config.DonateCancellationProperties;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DonationCancellationRepositoryTest {
    @TempDir Path temp;

    @Test
    void persistsCancellationAndCompletedCredit() {
        DonateCancellationProperties properties = new DonateCancellationProperties();
        properties.setDatabasePath(temp.resolve("donations").toString());
        DonationCancellationRepository repository = new DonationCancellationRepository(properties);
        repository.initialize();
        DonationOrder order = new DonationOrder("111200000007909", "10701", "PAYMENT_SUCCESS", null,
                "2026-09-28T12:36:39.94", "2026-09-28T12:37:35.087", "ES", "ONLINE",
                "", null, "", null, null);

        repository.requested(order, "execution-1");
        repository.cancellationAccepted(order.orderId(), 200);
        repository.creditFound(order.orderId(), "credit-1");
        repository.creditChecked(order.orderId(), "credit-1", "COMPLETED", true);

        DonationCancellationRecord stored = repository.find(order.orderId());
        assertThat(stored.operationStatus()).isEqualTo(DonationCancellationRepository.COMPLETED);
        assertThat(stored.cancellationHttpStatus()).isEqualTo(200);
        assertThat(stored.creditId()).isEqualTo("credit-1");
        assertThat(stored.creditStatus()).isEqualTo("COMPLETED");
        assertThat(stored.creditVerifiedAt()).isNotNull();
    }

    @Test
    void marksInterruptedRecordsForReviewAfterRestart() {
        DonateCancellationProperties properties = new DonateCancellationProperties();
        properties.setDatabasePath(temp.resolve("restart").toString());
        DonationCancellationRepository first = new DonationCancellationRepository(properties);
        first.initialize();
        DonationOrder order = new DonationOrder("111200000007910", "10701", "CANCELED", "credit-2",
                "", "", "ES", "ONLINE", "", null, "", null, null);
        first.requested(order, "execution-2");
        first.cancellationAccepted(order.orderId(), 200);
        first.creditFound(order.orderId(), "credit-2");

        DonationCancellationRepository restarted = new DonationCancellationRepository(properties);
        restarted.initialize();

        DonationCancellationRecord stored = restarted.find(order.orderId());
        assertThat(stored.operationStatus()).isEqualTo(DonationCancellationRepository.REVIEW_REQUIRED);
        assertThat(stored.reviewRequired()).isTrue();
    }
}
