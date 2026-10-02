package com.inditex.sos.dailytasks;

import com.inditex.sos.reports.domain.ExecutionStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class DailyTaskExecution {
    private final UUID id = UUID.randomUUID();
    private final Instant createdAt = Instant.now();
    private final List<String> issueKeys = new ArrayList<>();
    private volatile ExecutionStatus status = ExecutionStatus.PENDING;
    private volatile String stage = "PENDING";
    private volatile String message = "Ejecución en cola";
    private volatile int completedTasks;
    private volatile int percent;
    private volatile Instant startedAt;
    private volatile Instant finishedAt;

    public synchronized void progress(String stage, String message, int completedTasks, int percent) {
        status = ExecutionStatus.RUNNING;
        if (startedAt == null) startedAt = Instant.now();
        this.stage = stage;
        this.message = message;
        this.completedTasks = completedTasks;
        this.percent = percent;
    }

    public synchronized void issueCreated(String issueKey) {
        issueKeys.add(issueKey);
    }

    public synchronized void completed() {
        status = ExecutionStatus.COMPLETED;
        stage = "COMPLETED";
        message = "Tareas diarias creadas y vinculadas";
        completedTasks = issueKeys.size();
        percent = 100;
        finishedAt = Instant.now();
    }

    public synchronized void failed(String message) {
        status = ExecutionStatus.FAILED;
        stage = "FAILED";
        this.message = message;
        finishedAt = Instant.now();
    }

    public UUID id() { return id; }
    public Instant createdAt() { return createdAt; }
    public ExecutionStatus status() { return status; }
    public String stage() { return stage; }
    public String message() { return message; }
    public int completedTasks() { return completedTasks; }
    public int percent() { return percent; }
    public Instant startedAt() { return startedAt; }
    public Instant finishedAt() { return finishedAt; }
    public synchronized List<String> issueKeys() { return List.copyOf(issueKeys); }
}
