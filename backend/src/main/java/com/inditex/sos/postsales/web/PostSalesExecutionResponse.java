package com.inditex.sos.postsales.web;

import com.inditex.sos.postsales.domain.PostSalesExecution;
import com.inditex.sos.postsales.domain.PostSalesResult;
import com.inditex.sos.reports.domain.ExecutionStatus;
import java.time.Instant;
import java.util.UUID;

public record PostSalesExecutionResponse(UUID id, ExecutionStatus status, String stage, String message, long rows,
        Integer percent, Instant createdAt, Instant startedAt, Instant finishedAt, ResultResponse result) {
    static PostSalesExecutionResponse from(PostSalesExecution execution) {
        return new PostSalesExecutionResponse(execution.id(), execution.status(), execution.stage(), execution.message(),
                execution.rows(), execution.percent(), execution.createdAt(), execution.startedAt(), execution.finishedAt(),
                ResultResponse.from(execution.result()));
    }

    public record ResultResponse(String id, String name, long rows, long totalSql, long totalMongo, long matched,
            long onlySql, long onlyMongo, long review, double matchPercentage) {
        static ResultResponse from(PostSalesResult result) {
            return result == null ? null : new ResultResponse(result.id(), result.name(), result.rows(), result.totalSql(),
                    result.totalMongo(), result.matched(), result.onlySql(), result.onlyMongo(), result.review(),
                    result.matchPercentage());
        }
    }
}
