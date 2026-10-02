package com.inditex.sos.cuadretec.application;

import com.inditex.sos.cuadretec.domain.CuadreTecSummary;
import java.time.Instant;
import java.util.UUID;

public final class CuadreTecExecution {
    private final UUID id = UUID.randomUUID();
    private final Instant createdAt = Instant.now();
    private volatile String status = "PENDING";
    private volatile String stage = "PENDING";
    private volatile String message = "Ejecución en cola";
    private volatile long rows;
    private volatile Integer percent = 0;
    private volatile Instant startedAt;
    private volatile Instant finishedAt;
    private volatile CuadreTecSummary result;

    public synchronized void progress(String valueStage, String valueMessage, long valueRows, Integer valuePercent) {
        status = "RUNNING"; if (startedAt == null) startedAt = Instant.now(); stage = valueStage; message = valueMessage; rows = valueRows; percent = valuePercent;
    }
    public synchronized void completed(CuadreTecSummary value) { result = value; rows = value.total(); status = "COMPLETED"; stage = "COMPLETED"; message = "Cuadre TEC generado"; percent = 100; finishedAt = Instant.now(); }
    public synchronized void failed(String value) { status = "FAILED"; stage = "FAILED"; message = value; percent = null; finishedAt = Instant.now(); }
    public UUID id() { return id; } public Instant createdAt() { return createdAt; } public String status() { return status; }
    public String stage() { return stage; } public String message() { return message; } public long rows() { return rows; }
    public Integer percent() { return percent; } public Instant startedAt() { return startedAt; } public Instant finishedAt() { return finishedAt; }
    public CuadreTecSummary result() { return result; }
}
