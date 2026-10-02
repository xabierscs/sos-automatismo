package com.inditex.sos.dailytasks;

import com.inditex.sos.reports.domain.ExecutionStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DailyTaskExecutionResponse(UUID id, ExecutionStatus status, String stage,
        String message, int completedTasks, int totalTasks, int percent, List<String> issueKeys,
        Instant createdAt, Instant startedAt, Instant finishedAt) {
    static DailyTaskExecutionResponse from(DailyTaskExecution execution) {
        return new DailyTaskExecutionResponse(execution.id(), execution.status(), execution.stage(),
                execution.message(), execution.completedTasks(), 4, execution.percent(),
                execution.issueKeys(), execution.createdAt(), execution.startedAt(), execution.finishedAt());
    }
}
