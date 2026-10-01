package com.inditex.sos.aftersales.orders;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReviveOrderExecutionResponse(UUID id, ReviveOrderExecution.Status status, String stage,
        String message, int total, int processed, Integer percent, Instant createdAt, Instant startedAt,
        Instant finishedAt, List<ReviveOrderExecution.OrderResult> results) {

    static ReviveOrderExecutionResponse from(ReviveOrderExecution execution) {
        return new ReviveOrderExecutionResponse(execution.id(), execution.status(), execution.stage(),
                execution.message(), execution.total(), execution.processed(), execution.percent(),
                execution.createdAt(), execution.startedAt(), execution.finishedAt(), execution.results());
    }
}
