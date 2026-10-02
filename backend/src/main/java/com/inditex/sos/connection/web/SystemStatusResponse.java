package com.inditex.sos.connection.web;

import com.inditex.sos.connection.domain.ConnectionStatus;
import java.time.Instant;
import java.util.List;

public record SystemStatusResponse(
        String overallState,
        boolean operationInProgress,
        Instant generatedAt,
        List<ConnectionStatus> services) {

    public SystemStatusResponse {
        services = List.copyOf(services);
    }
}
