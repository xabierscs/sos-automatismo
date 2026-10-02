package com.inditex.sos.postsales.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.inditex.sos.postsales.application.PostSalesReconciliationRunner.SqlOrder;
import com.inditex.sos.postsales.domain.PostSalesRow;
import com.inditex.sos.postsales.infrastructure.RetoolPostSalesClient.MongoOrder;
import java.util.List;
import org.junit.jupiter.api.Test;

class PostSalesReconciliationRunnerTest {
    @Test
    void reconcilesBothSourcesAndClassifiesStatuses() {
        List<PostSalesRow> rows = PostSalesReconciliationRunner.reconcile(
                List.of(new SqlOrder("1", "10", "2026-09-30", "SENT", "ZARA_EK"),
                        new SqlOrder("2", "20", "2026-09-30", "DELIVERED", "ZARA_UK")),
                List.of(new MongoOrder("1", "10", "2026-09-30", "SHIPPED"),
                        new MongoOrder("3", "30", "2026-09-30", "CREATED")));

        assertThat(rows).extracting(PostSalesRow::result)
                .containsExactly("CUADRADO", "SOLO EN SQL", "SOLO EN MONGO");
        assertThat(rows).extracting(PostSalesRow::caseName)
                .containsExactly("OK", "SOLO EN SQL", "SOLO EN MONGO");
    }

    @Test
    void equivalenceIsCaseInsensitiveAndKeepsIncidenceForReview() {
        assertThat(PostSalesReconciliationRunner.equivalent(" paid ", "accepted")).isTrue();
        assertThat(PostSalesReconciliationRunner.equivalent("INCIDENCE", "INCIDENCE")).isFalse();
        assertThat(PostSalesReconciliationRunner.equivalent("PENDING_SHIPPING", "RECEIVED")).isFalse();
    }
}
