package com.inditex.sos.aftersales.orders;

import com.inditex.sos.aftersales.AftersalesSession;
import com.inditex.sos.aftersales.AftersalesSessionService;
import com.inditex.sos.config.AftersalesProperties;
import com.inditex.sos.logs.infrastructure.OperationalLogRepository;
import jakarta.annotation.PreDestroy;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

@Service
public class ReviveOrderExecutionService {
    private static final Path LOG_ROOT = Path.of("logs", "revivir-pedido");
    private static final DateTimeFormatter LOG_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("HH-mm");
    private static final DateTimeFormatter LOG_FILE_TIME = DateTimeFormatter.ofPattern("HH-mm-ss");
    private final AftersalesSessionService sessionService;
    private final ReviveOrderRemoteClient remoteClient;
    private final AftersalesProperties properties;
    private final OperationalLogRepository logRepository;
    private final Map<UUID, ReviveOrderExecution> executions = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public ReviveOrderExecutionService(AftersalesSessionService sessionService,
            ReviveOrderRemoteClient remoteClient, AftersalesProperties properties,
            OperationalLogRepository logRepository) {
        this.sessionService = sessionService;
        this.remoteClient = remoteClient;
        this.properties = properties;
        this.logRepository = logRepository;
    }

    public ReviveOrderExecution start(List<ReviveOrdersRequest.Order> requestedOrders) {
        LinkedHashMap<String, ReviveOrdersRequest.Order> distinct = new LinkedHashMap<>();
        requestedOrders.forEach(order -> distinct.putIfAbsent(order.orderId().trim(), order));
        List<ReviveOrdersRequest.Order> orders = List.copyOf(distinct.values());
        ReviveOrderExecution execution = new ReviveOrderExecution(orders.size());
        executions.put(execution.id(), execution);
        executor.submit(() -> execute(execution, orders));
        return execution;
    }

    public ReviveOrderExecution find(UUID id) {
        ReviveOrderExecution execution = executions.get(id);
        if (execution == null) throw new IllegalArgumentException("Ejecucion de revivir pedidos no encontrada");
        return execution;
    }

    private void execute(ReviveOrderExecution execution, List<ReviveOrdersRequest.Order> orders) {
        Path logFile = null;
        AtomicLong sequence = new AtomicLong();
        try {
            logFile = createLogFile(execution.id());
            registerLog(logFile, "REVIVE");
            log(execution, logFile, sequence, "INFO", "Inicio de ejecucion para " + orders.size() + " pedido(s)", null);
            AftersalesSession session = sessionService.ensureSession();
            for (int index = 0; index < orders.size(); index++) {
                processOrder(execution, orders.get(index), index, session.sessionCookie(), logFile, sequence);
            }
            execution.completed();
            log(execution, logFile, sequence, "INFO", execution.message(), null);
        } catch (Exception exception) {
            execution.failed(safeMessage(exception));
            if (logFile != null) log(execution, logFile, sequence, "ERROR", execution.message(), null);
        }
    }

    private void processOrder(ReviveOrderExecution execution, ReviveOrdersRequest.Order order, int index,
            String sessionCookie, Path logFile, AtomicLong sequence) {
        int base = index * 100 / execution.total();
        int span = 100 / execution.total();
        try {
            execution.running("TRACKING", label(order, "Actualizando tracking a IN_TRANSIT"), base);
            log(execution, logFile, sequence, "INFO", "Actualizando tracking a IN_TRANSIT", order);
            remoteClient.updateTracking(order.orderId(), sessionCookie, false);

            execution.progress("WAITING_REVIVE", label(order, "Esperando para revivir"), base + span / 4);
            log(execution, logFile, sequence, "INFO", "Espera previa a revive-order", order);
            waitBetweenSteps();

            execution.progress("REVIVING", label(order, "Reviviendo pedido"), base + span / 2);
            log(execution, logFile, sequence, "INFO", "Llamando a revive-order", order);
            remoteClient.revive(order.orderId(), order.storeId());

            execution.progress("WAITING_SYNC", label(order, "Esperando para sincronizar"), base + span * 3 / 4);
            log(execution, logFile, sequence, "INFO", "Espera previa a sincronizacion", order);
            waitBetweenSteps();

            execution.progress("SYNCHRONIZING", label(order, "Sincronizando pedido"), base + span * 9 / 10);
            log(execution, logFile, sequence, "INFO", "Sincronizando tracking con syncroOrder=true", order);
            remoteClient.updateTracking(order.orderId(), sessionCookie, true);
            execution.addResult(new ReviveOrderExecution.OrderResult(order.orderId(), order.storeId(), true, null));
            log(execution, logFile, sequence, "INFO", "Pedido revivido y sincronizado", order);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Ejecucion interrumpida", exception);
        } catch (Exception exception) {
            String message = safeMessage(exception);
            execution.addResult(new ReviveOrderExecution.OrderResult(order.orderId(), order.storeId(), false, message));
            log(execution, logFile, sequence, "ERROR", message, order);
        }
    }

    private void waitBetweenSteps() throws InterruptedException {
        Thread.sleep(properties.getReviveStepDelay());
    }

    private void log(ReviveOrderExecution execution, Path file, AtomicLong sequence, String level,
            String message, ReviveOrdersRequest.Order order) {
        Map<String, List<String>> identifiers = order == null ? Map.of() : Map.of(
                "ORDER_ID", List.of(order.orderId()), "STORE_ID", List.of(String.valueOf(order.storeId())));
        logRepository.append(logId(file), sequence.incrementAndGet(), Instant.now(), level, message, identifiers, List.of());
    }

    private static Path createLogFile(UUID executionId) {
        LocalDateTime now = LocalDateTime.now();
        Path dayRoot = LOG_ROOT.resolve(now.format(LOG_DATE));
        Path directory = dayRoot.resolve(now.format(LOG_TIME) + "-" + executionId.toString().substring(0, 8));
        return directory.resolve(now.format(LOG_FILE_TIME) + "-revive.jsonl");
    }

    private void registerLog(Path file, String operation) {
        Path relative = LOG_ROOT.relativize(file);
        logRepository.create(logId(file), "revivir-pedido", relative.getName(0).toString(),
                relative.getName(1).toString(), file.getFileName().toString(), operation, List.of(), Instant.now());
    }

    private static String logId(Path path) {
        String value = path.toString().replace('\\', '/');
        return value.startsWith("logs/") ? value.substring(5) : value;
    }

    private static String label(ReviveOrdersRequest.Order order, String action) {
        return action + " (" + order.orderId() + ")";
    }

    private static String safeMessage(Exception exception) {
        return exception.getMessage() == null || exception.getMessage().isBlank()
                ? exception.getClass().getSimpleName() : exception.getMessage();
    }

    @PreDestroy
    void close() { executor.shutdownNow(); }
}
