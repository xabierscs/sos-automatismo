package com.inditex.sos.donations;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class DonationExecution {
    public enum Status { PENDING, RUNNING, COMPLETED, FAILED, CANCELLED }
    public record OrderResult(String orderId, String storeId, boolean success, String creditId,
                              String creditStatus, String error) { }

    private final UUID id = UUID.randomUUID();
    private final int total;
    private final Instant createdAt = Instant.now();
    private final List<OrderResult> results = new ArrayList<>();
    private volatile Status status = Status.PENDING;
    private volatile String stage = "PENDING";
    private volatile String message = "Ejecucion en cola";
    private volatile String currentOrderId;
    private volatile String currentCreditId;
    private volatile String currentCreditStatus;
    private volatile int processed;
    private volatile int percent;
    private volatile boolean cancellationRequested;
    private volatile Instant startedAt;
    private volatile Instant finishedAt;

    DonationExecution(int total) { this.total = total; }
    synchronized void progress(String stage, String message, String orderId, String creditId,
                               String creditStatus, int percent) {
        status = Status.RUNNING;
        if (startedAt == null) startedAt = Instant.now();
        this.stage = stage; this.message = message; this.currentOrderId = orderId;
        this.currentCreditId = creditId; this.currentCreditStatus = creditStatus;
        this.percent = Math.min(99, Math.max(0, percent));
    }
    synchronized void addResult(OrderResult result) { results.add(result); processed = results.size(); }
    synchronized void completed() { status = Status.COMPLETED; stage = "COMPLETED"; message = "Donaciones canceladas y creditos verificados"; percent = 100; finishedAt = Instant.now(); }
    synchronized void failed(String error) { status = Status.FAILED; stage = "FAILED"; message = error; finishedAt = Instant.now(); }
    synchronized void cancelled() { status = Status.CANCELLED; stage = "CANCELLED"; message = "Ejecucion detenida por el usuario"; finishedAt = Instant.now(); }
    public void requestCancellation() { cancellationRequested = true; }
    public boolean cancellationRequested() { return cancellationRequested; }
    public UUID id() { return id; }
    public Status status() { return status; }
    public String stage() { return stage; }
    public String message() { return message; }
    public String currentOrderId() { return currentOrderId; }
    public String currentCreditId() { return currentCreditId; }
    public String currentCreditStatus() { return currentCreditStatus; }
    public int total() { return total; }
    public int processed() { return processed; }
    public int percent() { return percent; }
    public Instant createdAt() { return createdAt; }
    public Instant startedAt() { return startedAt; }
    public Instant finishedAt() { return finishedAt; }
    public synchronized List<OrderResult> results() { return List.copyOf(results); }
}
