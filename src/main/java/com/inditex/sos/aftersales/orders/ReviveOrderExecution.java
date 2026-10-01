package com.inditex.sos.aftersales.orders;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ReviveOrderExecution {
    public enum Status { PENDING, RUNNING, COMPLETED, FAILED }
    public record OrderResult(String orderId, int storeId, boolean success, String error) { }

    private final UUID id = UUID.randomUUID();
    private final int total;
    private final Instant createdAt = Instant.now();
    private final List<OrderResult> results = new ArrayList<>();
    private volatile Status status = Status.PENDING;
    private volatile String stage = "PENDING";
    private volatile String message = "Ejecucion en cola";
    private volatile int processed;
    private volatile Integer percent = 0;
    private volatile Instant startedAt;
    private volatile Instant finishedAt;

    ReviveOrderExecution(int total) { this.total = total; }

    synchronized void running(String stage, String message, int percent) {
        status = Status.RUNNING;
        if (startedAt == null) startedAt = Instant.now();
        progress(stage, message, percent);
    }

    synchronized void progress(String stage, String message, int percent) {
        this.stage = stage;
        this.message = message;
        this.percent = Math.min(99, percent);
    }

    synchronized void addResult(OrderResult result) {
        results.add(result);
        processed = results.size();
    }

    synchronized void completed() {
        status = Status.COMPLETED;
        stage = "COMPLETED";
        long errors = results.stream().filter(result -> !result.success()).count();
        message = errors == 0 ? "Todos los pedidos se han revivido"
                : "Proceso completado con " + errors + " pedido(s) con error";
        percent = 100;
        finishedAt = Instant.now();
    }

    synchronized void failed(String error) {
        status = Status.FAILED;
        stage = "FAILED";
        message = error;
        percent = null;
        finishedAt = Instant.now();
    }

    public UUID id() { return id; }
    public Status status() { return status; }
    public String stage() { return stage; }
    public String message() { return message; }
    public int total() { return total; }
    public int processed() { return processed; }
    public Integer percent() { return percent; }
    public Instant createdAt() { return createdAt; }
    public Instant startedAt() { return startedAt; }
    public Instant finishedAt() { return finishedAt; }
    public synchronized List<OrderResult> results() { return List.copyOf(results); }
}
