package com.inditex.sos.connection.web;

import com.inditex.sos.connection.application.ConnectionOrchestrator;
import com.inditex.sos.connection.application.ConnectionStatusRegistry;
import com.inditex.sos.connection.domain.ConnectionState;
import com.inditex.sos.connection.domain.ConnectionStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/system")
public class SystemController {
    private final ConnectionStatusRegistry registry;
    private final ConnectionOrchestrator orchestrator;

    public SystemController(ConnectionStatusRegistry registry, ConnectionOrchestrator orchestrator) {
        this.registry = registry;
        this.orchestrator = orchestrator;
    }

    @GetMapping("/status")
    public SystemStatusResponse status() {
        List<ConnectionStatus> services = registry.snapshot();
        boolean allStopped = services.stream().allMatch(status -> status.state() == ConnectionState.STOPPED);
        String overall = allStopped ? "STOPPED"
                : services.stream().anyMatch(status -> status.state() == ConnectionState.ERROR)
                ? "ERROR"
                : services.stream().anyMatch(status -> status.state() == ConnectionState.DEGRADED)
                        ? "DEGRADED"
                        : services.stream().anyMatch(status -> status.state() == ConnectionState.STARTING
                                || status.state() == ConnectionState.AUTHENTICATING)
                                ? "STARTING" : "READY";
        return new SystemStatusResponse(overall, orchestrator.isOperationInProgress(), Instant.now(), services);
    }

    @PostMapping("/connections/stop")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> stop() {
        orchestrator.stopAsync();
        return Map.of("message", "Parada iniciada");
    }

    @PostMapping("/connections/restart")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> restart() {
        orchestrator.restartAsync();
        return Map.of("message", "Reinicio iniciado");
    }
}
