package com.inditex.sos.aftersales.orders;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RepaymentLinkExecutionResponse(UUID id, RepaymentLinkExecution.Status status, String stage,
        String message, int total, int processed, Integer percent, Instant createdAt, Instant startedAt,
        Instant finishedAt, List<RepaymentLinkExecution.OrderResult> results) {
    static RepaymentLinkExecutionResponse from(RepaymentLinkExecution execution) {
        return new RepaymentLinkExecutionResponse(execution.id(), execution.status(), execution.stage(),
                execution.message(), execution.total(), execution.processed(), execution.percent(),
                execution.createdAt(), execution.startedAt(), execution.finishedAt(), execution.results());
    }
}
