package com.inditex.sos.postsales.domain;

import com.inditex.sos.reports.domain.ExecutionStatus;
import java.time.Instant;
import java.util.UUID;

public final class PostSalesExecution {
    private final UUID id = UUID.randomUUID();
    private final Instant createdAt = Instant.now();
    private volatile ExecutionStatus status = ExecutionStatus.PENDING;
    private volatile String stage = "PENDING";
    private volatile String message = "Ejecución en cola";
    private volatile long rows;
    private volatile Integer percent = 0;
    private volatile Instant startedAt;
    private volatile Instant finishedAt;
    private volatile PostSalesResult result;

    public synchronized void progress(String stage, String message, long rows, Integer percent) {
        status = ExecutionStatus.RUNNING;
        if (startedAt == null) startedAt = Instant.now();
        this.stage = stage;
        this.message = message;
        this.rows = rows;
        this.percent = percent;
    }

    public synchronized void completed(PostSalesResult result) {
        this.result = result;
        rows = result.rows();
        status = ExecutionStatus.COMPLETED;
        stage = "COMPLETED";
        message = "Cuadre generado";
        percent = 100;
        finishedAt = Instant.now();
    }

    public synchronized void failed(String message) {
        status = ExecutionStatus.FAILED;
        stage = "FAILED";
        this.message = message;
        percent = null;
        finishedAt = Instant.now();
    }

    public UUID id() { return id; }
    public Instant createdAt() { return createdAt; }
    public ExecutionStatus status() { return status; }
    public String stage() { return stage; }
    public String message() { return message; }
    public long rows() { return rows; }
    public Integer percent() { return percent; }
    public Instant startedAt() { return startedAt; }
    public Instant finishedAt() { return finishedAt; }
    public PostSalesResult result() { return result; }
}
