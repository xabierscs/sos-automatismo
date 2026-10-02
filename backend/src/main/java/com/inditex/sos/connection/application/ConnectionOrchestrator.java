package com.inditex.sos.connection.application;

import com.inditex.sos.aftersales.AftersalesSessionService;
import com.inditex.sos.config.ConnectionProperties;
import com.inditex.sos.config.CuadreTecProperties;
import com.inditex.sos.connection.domain.ConnectionState;
import com.inditex.sos.connection.domain.ServiceName;
import com.inditex.sos.connection.infrastructure.AwsSsoService;
import com.inditex.sos.connection.infrastructure.DependencyHealthService;
import com.inditex.sos.connection.infrastructure.DependencyHealthService.HealthResult;
import com.inditex.sos.connection.infrastructure.TunnelService;
import com.inditex.sos.cuadretec.infrastructure.CuadreTecCredentialsProvider;
import com.inditex.sos.cuadretec.infrastructure.DataGravityClient;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Service
public class ConnectionOrchestrator {
    private static final Logger LOGGER = LoggerFactory.getLogger(ConnectionOrchestrator.class);
    private static final List<ServiceName> TUNNELED_SERVICES =
            List.of(ServiceName.AURORA, ServiceName.OPENSEARCH, ServiceName.IMPORTER);

    private final ConnectionProperties properties;
    private final ConnectionStatusRegistry registry;
    private final AwsSsoService awsSsoService;
    private final TunnelService tunnelService;
    private final DependencyHealthService healthService;
    private final AftersalesSessionService aftersalesSessionService;
    private final CuadreTecProperties cuadreTecProperties;
    private final CuadreTecCredentialsProvider cuadreTecCredentials;
    private final DataGravityClient dataGravityClient;
    private final AtomicBoolean operationInProgress = new AtomicBoolean();
    private final AtomicLong generation = new AtomicLong();
    private final ExecutorService lifecycleExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "connection-lifecycle");
        thread.setDaemon(true);
        return thread;
    });
    private volatile ScheduledExecutorService healthScheduler;
    private volatile ScheduledExecutorService dataGravityScheduler;

    public ConnectionOrchestrator(ConnectionProperties properties, ConnectionStatusRegistry registry,
            AwsSsoService awsSsoService, TunnelService tunnelService,
            DependencyHealthService healthService, AftersalesSessionService aftersalesSessionService,
            CuadreTecProperties cuadreTecProperties, CuadreTecCredentialsProvider cuadreTecCredentials,
            DataGravityClient dataGravityClient) {
        this.properties = properties;
        this.registry = registry;
        this.awsSsoService = awsSsoService;
        this.tunnelService = tunnelService;
        this.healthService = healthService;
        this.aftersalesSessionService = aftersalesSessionService;
        this.cuadreTecProperties = cuadreTecProperties;
        this.cuadreTecCredentials = cuadreTecCredentials;
        this.dataGravityClient = dataGravityClient;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (properties.isAutoStart()) {
            submit(Operation.START);
        }
    }

    public void stopAsync() {
        submit(Operation.STOP);
    }

    public void restartAsync() {
        submit(Operation.RESTART);
    }

    public boolean isOperationInProgress() {
        return operationInProgress.get();
    }

    private void submit(Operation operation) {
        if (!operationInProgress.compareAndSet(false, true)) {
            throw new OperationInProgressException();
        }
        lifecycleExecutor.submit(() -> {
            try {
                if (operation == Operation.STOP || operation == Operation.RESTART) {
                    stopInternal();
                }
                if (operation == Operation.START || operation == Operation.RESTART) {
                    startInternal();
                }
            } catch (RuntimeException exception) {
                LOGGER.error("Fallo en operacion {} de conexiones", operation, exception);
            } finally {
                operationInProgress.set(false);
            }
        });
    }

    private void startInternal() {
        long currentGeneration = generation.incrementAndGet();
        startDataGravity(currentGeneration);
        startAftersalesSession();
        startDataGravityScheduler(currentGeneration);
        registry.update(ServiceName.AWS_SSO, ConnectionState.AUTHENTICATING,
                "Verificando sesion AWS SSO", "");
        try {
            awsSsoService.ensureSession();
            registry.update(ServiceName.AWS_SSO, ConnectionState.CONNECTED, "Sesion AWS SSO valida", "");
        } catch (RuntimeException exception) {
            registry.update(ServiceName.AWS_SSO, ConnectionState.ERROR, safeMessage(exception), "");
            markUnconfiguredOrError("AWS SSO no disponible");
            startHealthScheduler();
            return;
        }

        for (ServiceName service : TUNNELED_SERVICES) {
            if (tunnelService.definition(service).isEmpty()) {
                registry.update(service, ConnectionState.STOPPED, "No configurado", "");
                continue;
            }
            registry.update(service, ConnectionState.STARTING, "Iniciando tunel SSM", tunnelService.endpoint(service));
            try {
                tunnelService.start(service);
            } catch (RuntimeException exception) {
                registry.update(service, ConnectionState.ERROR, safeMessage(exception), tunnelService.endpoint(service));
            }
        }
        runHealthChecks();
        startHealthScheduler();
    }

    private void startDataGravity(long expectedGeneration) {
        if (!cuadreTecCredentials.hasCredentials()) {
            dataGravityClient.deactivate();
            registry.update(ServiceName.DATAGRAVITY, ConnectionState.STOPPED,
                    "Credenciales no configuradas", dataGravityEndpoint());
            return;
        }
        dataGravityClient.activate();
        registry.update(ServiceName.DATAGRAVITY, ConnectionState.AUTHENTICATING,
                "Autenticando en DataGravity", dataGravityEndpoint());
        checkDataGravity(expectedGeneration);
    }

    private void checkDataGravity(long expectedGeneration) {
        if (generation.get() != expectedGeneration || !dataGravityClient.isActive()) return;
        try {
            long count = dataGravityClient.healthCount();
            if (generation.get() == expectedGeneration && dataGravityClient.isActive()) {
                registry.update(ServiceName.DATAGRAVITY, ConnectionState.CONNECTED,
                        "Disponible, " + count + " registros", dataGravityEndpoint());
            }
        } catch (RuntimeException exception) {
            if (generation.get() == expectedGeneration && dataGravityClient.isActive()) {
                registry.update(ServiceName.DATAGRAVITY, ConnectionState.ERROR,
                        safeMessage(exception), dataGravityEndpoint());
            }
        }
    }

    private String dataGravityEndpoint() {
        try {
            URI uri = URI.create(cuadreTecProperties.getDataUrl());
            return uri.getScheme() + "://" + uri.getHost();
        } catch (IllegalArgumentException exception) {
            return "DataGravity";
        }
    }

    private void startAftersalesSession() {
        if (!aftersalesSessionService.isEnabled()) {
            registry.update(ServiceName.AFTERSALES_SESSION, ConnectionState.STOPPED,
                    "Deshabilitado", "");
            return;
        }
        if (!aftersalesSessionService.hasCredentials()) {
            registry.update(ServiceName.AFTERSALES_SESSION, ConnectionState.STOPPED,
                    "Credenciales no configuradas", "");
            return;
        }
        registry.update(ServiceName.AFTERSALES_SESSION, ConnectionState.AUTHENTICATING,
                "Autenticando en OpenAM", "");
        try {
            aftersalesSessionService.ensureSession();
            registry.update(ServiceName.AFTERSALES_SESSION, ConnectionState.CONNECTED,
                    "Token OpenAM y cookie session disponibles en memoria", "");
        } catch (RuntimeException exception) {
            registry.update(ServiceName.AFTERSALES_SESSION, ConnectionState.ERROR,
                    safeMessage(exception), "");
        }
    }

    private void runHealthChecks() {
        for (ServiceName service : TUNNELED_SERVICES) {
            if (tunnelService.definition(service).isEmpty()) {
                continue;
            }
            try {
                HealthResult result = healthService.check(service);
                ConnectionState state = result.connected() ? ConnectionState.CONNECTED
                        : result.starting() ? ConnectionState.STARTING : ConnectionState.DEGRADED;
                registry.update(service, state, result.message(), tunnelService.endpoint(service));
            } catch (RuntimeException exception) {
                registry.update(service, ConnectionState.ERROR, safeMessage(exception), tunnelService.endpoint(service));
            }
        }
        refreshAftersalesSessionIfNeeded();
    }

    private void refreshAftersalesSessionIfNeeded() {
        if (!aftersalesSessionService.isEnabled() || !aftersalesSessionService.hasCredentials()
                || aftersalesSessionService.currentSession().isPresent()) {
            return;
        }
        startAftersalesSession();
    }

    private synchronized void startHealthScheduler() {
        stopHealthScheduler();
        healthScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "connection-health");
            thread.setDaemon(true);
            return thread;
        });
        long interval = Math.max(1, properties.getHealthInterval().toSeconds());
        healthScheduler.scheduleWithFixedDelay(this::runHealthChecks, interval, interval, TimeUnit.SECONDS);
    }

    private synchronized void startDataGravityScheduler(long expectedGeneration) {
        stopDataGravityScheduler();
        if (!dataGravityClient.isActive()) return;
        dataGravityScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "datagravity-health");
            thread.setDaemon(true);
            return thread;
        });
        long interval = Math.max(1, cuadreTecProperties.getHealthInterval().toSeconds());
        dataGravityScheduler.scheduleWithFixedDelay(
                () -> checkDataGravity(expectedGeneration), interval, interval, TimeUnit.SECONDS);
    }

    private void stopInternal() {
        generation.incrementAndGet();
        stopHealthScheduler();
        stopDataGravityScheduler();
        tunnelService.stopAll();
        aftersalesSessionService.invalidate();
        dataGravityClient.deactivate();
        registry.update(ServiceName.AWS_SSO, ConnectionState.STOPPED, "Comprobaciones detenidas", "");
        TUNNELED_SERVICES.forEach(service -> registry.update(
                service, ConnectionState.STOPPED, "Detenido", tunnelService.endpoint(service)));
        registry.update(ServiceName.AFTERSALES_SESSION, ConnectionState.STOPPED,
                "Sesion eliminada de memoria", "");
        registry.update(ServiceName.DATAGRAVITY, ConnectionState.STOPPED,
                cuadreTecCredentials.hasCredentials() ? "Detenido" : "Credenciales no configuradas",
                dataGravityEndpoint());
    }

    private synchronized void stopDataGravityScheduler() {
        ScheduledExecutorService scheduler = dataGravityScheduler;
        dataGravityScheduler = null;
        if (scheduler != null) scheduler.shutdownNow();
    }

    private synchronized void stopHealthScheduler() {
        ScheduledExecutorService scheduler = healthScheduler;
        healthScheduler = null;
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

    private void markUnconfiguredOrError(String message) {
        TUNNELED_SERVICES.forEach(service -> registry.update(service,
                tunnelService.definition(service).isEmpty() ? ConnectionState.STOPPED : ConnectionState.ERROR,
                tunnelService.definition(service).isEmpty() ? "No configurado" : message,
                tunnelService.endpoint(service)));
    }

    private String safeMessage(RuntimeException exception) {
        return exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
    }

    @PreDestroy
    public void shutdown() {
        stopInternal();
        lifecycleExecutor.shutdownNow();
    }

    private enum Operation { START, STOP, RESTART }
}
