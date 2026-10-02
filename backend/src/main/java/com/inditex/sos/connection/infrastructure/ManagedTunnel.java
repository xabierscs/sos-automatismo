package com.inditex.sos.connection.infrastructure;

import com.inditex.sos.config.ConnectionProperties.TunnelDefinition;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class ManagedTunnel {
    private static final Logger LOGGER = LoggerFactory.getLogger(ManagedTunnel.class);
    private final TunnelDefinition definition;
    private volatile Process process;
    private volatile Instant startedAt;
    private volatile String resolvedHost = "";

    ManagedTunnel(TunnelDefinition definition) {
        this.definition = definition;
    }

    synchronized void start(String profile, String bastion, String document, String host) {
        if (isProcessAlive()) {
            return;
        }
        stopPluginOnLocalPort();
        resolvedHost = host;
        List<String> command = List.of(
                "aws", "ssm", "start-session", "--profile", profile, "--target", bastion,
                "--document-name", document, "--parameters",
                "portNumber=" + definition.getRemotePort() + ",localPortNumber="
                        + definition.getLocalPort() + ",host=" + host);
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
            startedAt = Instant.now();
            consumeOutput(process);
        } catch (IOException exception) {
            throw new TunnelException("No se pudo iniciar el tunel " + definition.getId(), exception);
        }
    }

    synchronized void stop() {
        Process current = process;
        process = null;
        if (current != null && current.isAlive()) {
            current.destroy();
            try {
                if (!current.waitFor(5, TimeUnit.SECONDS)) {
                    current.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
        stopPluginOnLocalPort();
    }

    boolean isPortOpen(Duration timeout) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", definition.getLocalPort()),
                    Math.toIntExact(timeout.toMillis()));
            return true;
        } catch (IOException exception) {
            return false;
        }
    }

    boolean isProcessAlive() {
        Process current = process;
        return current != null && current.isAlive();
    }

    boolean withinGrace(Duration grace) {
        return startedAt != null && Instant.now().isBefore(startedAt.plus(grace));
    }

    TunnelDefinition definition() { return definition; }

    String resolvedHost() { return resolvedHost; }

    private void stopPluginOnLocalPort() {
        String port = Integer.toString(definition.getLocalPort());
        try {
            Process cleanup;
            if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
                String script = "$port='" + port + "'; Get-CimInstance Win32_Process "
                        + "-Filter \"Name = 'session-manager-plugin.exe'\" | "
                        + "Where-Object { $_.CommandLine -like ('*localPortNumber*' + $port + '*') } | "
                        + "ForEach-Object { Stop-Process -Id $_.ProcessId -Force }";
                String encodedScript = Base64.getEncoder().encodeToString(
                        script.getBytes(StandardCharsets.UTF_16LE));
                cleanup = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive",
                        "-EncodedCommand", encodedScript).start();
            } else {
                cleanup = new ProcessBuilder("pkill", "-f",
                        "session-manager-plugin.*localPortNumber[^0-9]*" + port + "\\b").start();
            }
            if (!cleanup.waitFor(5, TimeUnit.SECONDS)) {
                cleanup.destroyForcibly();
            }
        } catch (IOException exception) {
            LOGGER.warn("No se pudo limpiar el plugin SSM del puerto {}", port, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private void consumeOutput(Process current) {
        Thread thread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(current.getInputStream(), StandardCharsets.UTF_8))) {
                reader.lines().filter(line -> !line.isBlank())
                        .forEach(line -> LOGGER.info("Tunel {}: {}", definition.getId(), line));
            } catch (IOException exception) {
                LOGGER.debug("Fin del stream del tunel {}", definition.getId());
            }
        }, "ssm-" + definition.getId());
        thread.setDaemon(true);
        thread.start();
    }

    static class TunnelException extends RuntimeException {
        TunnelException(String message, Throwable cause) { super(message, cause); }
    }
}
