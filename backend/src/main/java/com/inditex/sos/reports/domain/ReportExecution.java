package com.inditex.sos.reports.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ReportExecution {
    private final UUID id;
    private final ReportType type;
    private final Instant createdAt;
    private volatile ExecutionStatus status = ExecutionStatus.PENDING;
    private volatile String stage = "PENDING";
    private volatile String message = "Ejecución en cola";
    private volatile long rows;
    private volatile Integer percent = 0;
    private volatile Instant startedAt;
    private volatile Instant finishedAt;
    private volatile List<ReportFile> files = List.of();

    public ReportExecution(ReportType type) {
        this.id = UUID.randomUUID();
        this.type = type;
        this.createdAt = Instant.now();
    }

    public synchronized void running(String stage, String message, Integer percent) {
        status = ExecutionStatus.RUNNING;
        if (startedAt == null) startedAt = Instant.now();
        progress(stage, message, rows, percent);
    }

    public synchronized void progress(String stage, String message, long rows, Integer percent) {
        this.stage = stage;
        this.message = message;
        this.rows = rows;
        this.percent = percent;
    }

    public synchronized void completed(List<ReportFile> generatedFiles) {
        files = List.copyOf(generatedFiles);
        rows = files.stream().mapToLong(ReportFile::rows).sum();
        status = ExecutionStatus.COMPLETED;
        stage = "COMPLETED";
        message = files.size() == 1 ? "Informe generado" : "Informes generados";
        percent = 100;
        finishedAt = Instant.now();
    }

    public synchronized void failed(String safeMessage) {
        status = ExecutionStatus.FAILED;
        stage = "FAILED";
        message = safeMessage;
        percent = null;
        finishedAt = Instant.now();
    }

    public UUID id() { return id; }
    public ReportType type() { return type; }
    public Instant createdAt() { return createdAt; }
    public ExecutionStatus status() { return status; }
    public String stage() { return stage; }
    public String message() { return message; }
    public long rows() { return rows; }
    public Integer percent() { return percent; }
    public Instant startedAt() { return startedAt; }
    public Instant finishedAt() { return finishedAt; }
    public List<ReportFile> files() { return files; }
}
