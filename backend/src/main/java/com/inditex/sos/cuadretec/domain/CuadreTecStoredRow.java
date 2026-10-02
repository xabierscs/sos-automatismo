package com.inditex.sos.cuadretec.domain;

import java.time.Instant;

public record CuadreTecStoredRow(long recordId, CuadreTecRow row, long commentVersion, boolean active,
        Instant firstSeenAt, Instant lastSeenAt, Instant disappearedAt) {
    public CuadreTecStoredRow {
        if (recordId < 1) throw new IllegalArgumentException("recordId no válido");
        row = java.util.Objects.requireNonNull(row);
        firstSeenAt = java.util.Objects.requireNonNull(firstSeenAt);
        lastSeenAt = java.util.Objects.requireNonNull(lastSeenAt);
    }
}
