package com.inditex.sos.connection.domain;

import java.time.Instant;
import java.util.Objects;

public record ConnectionStatus(
        ServiceName service,
        ConnectionState state,
        String message,
        String endpoint,
        Instant lastCheckedAt,
        Instant lastConnectedAt) {

    public ConnectionStatus {
        Objects.requireNonNull(service);
        Objects.requireNonNull(state);
        message = Objects.requireNonNullElse(message, "");
        endpoint = Objects.requireNonNullElse(endpoint, "");
    }
}
