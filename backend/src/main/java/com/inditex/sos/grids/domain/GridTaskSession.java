package com.inditex.sos.grids.domain;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GridTaskSession {
    public enum Status { IDLE, RUNNING, COMPLETED, FAILED }
    public enum Operation { CUADRE, CLEAN }

    private final UUID id = UUID.randomUUID();
    private final Instant createdAt = Instant.now();
    private Path logDirectory;
    private Path operationLogFile;
    private final List<LogEntry> logs = new ArrayList<>();
    private Status status = Status.IDLE;
    private Operation operation;
    private List<GridMarket> markets = List.of();
    private Instant startedAt;
    private Instant finishedAt;

    public GridTaskSession() { }

    public GridTaskSession(Path logDirectory) { this.logDirectory = logDirectory; }

    public synchronized void start(Operation operation, List<GridMarket> markets) {
        this.operation = operation;
        this.markets = List.copyOf(markets);
        this.status = Status.RUNNING;
        this.startedAt = Instant.now();
        this.finishedAt = null;
    }

    public synchronized void setOperationLogFile(Path operationLogFile) {
        this.operationLogFile = operationLogFile;
    }

    public synchronized void setLogDirectory(Path logDirectory) {
        if (this.logDirectory != null) throw new IllegalStateException("La sesion ya tiene directorio de logs");
        this.logDirectory = logDirectory;
    }

    public synchronized long addLog(String level, String message) {
        return addLog(level, message, Map.of());
    }

    public synchronized long addLog(String level, String message, Map<String, List<String>> identifiers) {
        long sequence = logs.size() + 1L;
        logs.add(new LogEntry(sequence, Instant.now(), level, message, identifiers));
        return sequence;
    }

    public synchronized void complete() {
        status = Status.COMPLETED;
        finishedAt = Instant.now();
    }

    public synchronized void fail() {
        status = Status.FAILED;
        finishedAt = Instant.now();
    }

    public UUID id() { return id; }
    public Instant createdAt() { return createdAt; }
    public synchronized Path logDirectory() { return logDirectory; }
    public synchronized Path operationLogFile() { return operationLogFile; }
    public synchronized Status status() { return status; }
    public synchronized Operation operation() { return operation; }
    public synchronized List<GridMarket> markets() { return markets; }
    public synchronized Instant startedAt() { return startedAt; }
    public synchronized Instant finishedAt() { return finishedAt; }
    public synchronized List<LogEntry> logs() { return List.copyOf(logs); }

    public record LogEntry(long sequence, Instant timestamp, String level, String message,
                           Map<String, List<String>> identifiers) {
        public LogEntry {
            identifiers = identifiers == null ? Map.of() : Map.copyOf(identifiers);
        }
    }
}
