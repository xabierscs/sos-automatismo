package com.inditex.sos.reports.web;

import com.inditex.sos.reports.domain.ExecutionStatus;
import com.inditex.sos.reports.domain.ReportExecution;
import com.inditex.sos.reports.domain.ReportFile;
import com.inditex.sos.reports.domain.ReportType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReportExecutionResponse(UUID id, ReportType type, ExecutionStatus status, String stage, String message,
        long rows, Integer percent, Instant createdAt, Instant startedAt, Instant finishedAt, List<FileResponse> files) {
    static ReportExecutionResponse from(ReportExecution execution) {
        return new ReportExecutionResponse(execution.id(), execution.type(), execution.status(), execution.stage(),
                execution.message(), execution.rows(), execution.percent(), execution.createdAt(), execution.startedAt(),
                execution.finishedAt(), execution.files().stream().map(file -> FileResponse.from(execution.id(), file)).toList());
    }

    public record FileResponse(String id, ReportType type, String name, long rows, long size, String downloadUrl) {
        static FileResponse from(UUID executionId, ReportFile file) {
            return new FileResponse(file.id(), file.type(), file.name(), file.rows(), file.size(),
                    "/api/resell-informes/executions/" + executionId + "/files/" + file.id());
        }
    }
}
