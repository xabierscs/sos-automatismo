package com.inditex.sos.donations;

import com.fasterxml.jackson.databind.JsonNode;
import com.inditex.sos.config.DonateCancellationProperties;
import com.inditex.sos.donations.DonateCancellationClient.ApiResponse;
import com.inditex.sos.logs.infrastructure.OperationalLogRepository;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

@Service
public class DonationCancellationService {
    private static final DateTimeFormatter LOG_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("HH-mm-ss");
    private final DonateCancellationClient client;
    private final DonateCredentialsProvider credentialsProvider;
    private final DonateCancellationProperties properties;
    private final OperationalLogRepository logs;
    private final DonationCancellationRepository repository;
    private final Map<UUID, DonationExecution> executions = new ConcurrentHashMap<>();
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public DonationCancellationService(DonateCancellationClient client, DonateCredentialsProvider credentialsProvider,
            DonateCancellationProperties properties, OperationalLogRepository logs,
            DonationCancellationRepository repository) {
        this.client = client; this.credentialsProvider = credentialsProvider;
        this.properties = properties; this.logs = logs; this.repository = repository;
    }

    public List<DonationOrder> inspect(List<String> requestedIds) {
        var credentials = credentialsProvider.get();
        String logId = createLog(UUID.randomUUID(), "INSPECT_DONATIONS");
        AtomicLong sequence = new AtomicLong();
        List<DonationOrder> orders = new ArrayList<>();
        for (String orderId : distinct(requestedIds)) {
            ApiResponse response = api(logId, sequence, "DONATION_QUERY", "POST", properties.getRetoolUrl(), 1,
                    orderId, null, null, () -> client.queryOrder(orderId, credentials.retoolApiKey()));
            JsonNode row = firstRow(response.body());
            if (row == null) throw new IllegalArgumentException("No se encontro la donacion " + orderId);
            DonationOrder order = toOrder(orderId, row);
            repository.reconcileCredit(orderId, order.creditId());
            orders.add(withCancellation(order, repository.find(orderId)));
        }
        return orders;
    }

    public DonationExecution start(List<String> requestedIds) {
        List<String> orderIds = distinct(requestedIds);
        if (orderIds.isEmpty()) throw new IllegalArgumentException("Selecciona al menos una donacion");
        for (String orderId : orderIds) {
            DonationCancellationRecord previous = repository.find(orderId);
            if (previous != null && (previous.cancellationAcceptedAt() != null
                    || DonationCancellationRepository.COMPLETED.equals(previous.operationStatus())
                    || DonationCancellationRepository.REVIEW_REQUIRED.equals(previous.operationStatus()))) {
                throw new IllegalStateException("La donacion " + orderId
                        + " ya fue cancelada por esta herramienta; revisa su credito en lugar de repetir la cancelacion");
            }
        }
        if (!running.compareAndSet(false, true)) throw new IllegalStateException("Ya existe una cancelacion de donaciones en curso");
        DonationExecution execution = new DonationExecution(orderIds.size());
        executions.put(execution.id(), execution);
        executor.submit(() -> execute(execution, orderIds));
        return execution;
    }

    public DonationExecution find(UUID id) {
        DonationExecution execution = executions.get(id);
        if (execution == null) throw new IllegalArgumentException("Ejecucion de cancelacion no encontrada");
        return execution;
    }

    public DonationExecution cancel(UUID id) {
        DonationExecution execution = find(id);
        execution.requestCancellation();
        return execution;
    }

    private void execute(DonationExecution execution, List<String> orderIds) {
        String logId = createLog(execution.id(), "CANCEL_DONATIONS");
        AtomicLong sequence = new AtomicLong();
        try {
            var credentials = credentialsProvider.get();
            log(logId, sequence, "INFO", "Inicio de cancelacion secuencial de " + orderIds.size() + " donacion(es)", null, null, null);
            for (int index = 0; index < orderIds.size(); index++) {
                ensureRunning(execution);
                process(execution, orderIds.get(index), index, credentials, logId, sequence);
            }
            execution.completed();
            log(logId, sequence, "INFO", execution.message(), null, null, null);
        } catch (CancellationRequested exception) {
            execution.cancelled();
            persistIncomplete(execution, execution.message());
            log(logId, sequence, "WARN", execution.message(), execution.currentOrderId(), null, execution.currentCreditId());
        } catch (Exception exception) {
            execution.failed(safeMessage(exception));
            persistIncomplete(execution, execution.message());
            log(logId, sequence, "ERROR", execution.message(), execution.currentOrderId(), null, execution.currentCreditId());
        } finally {
            running.set(false);
        }
    }

    private void process(DonationExecution execution, String orderId, int index,
            DonateCredentialsProvider.DonateCredentials credentials, String logId, AtomicLong sequence) {
        int base = index * 100 / execution.total();
        int span = 100 / execution.total();
        execution.progress("DONATION_QUERY", "Consultando donacion " + orderId, orderId, null, null, base);
        ApiResponse initial = api(logId, sequence, "DONATION_QUERY", "POST", properties.getRetoolUrl(), 1,
                orderId, null, null, () -> client.queryOrder(orderId, credentials.retoolApiKey()));
        JsonNode row = firstRow(initial.body());
        if (row == null) throw new IllegalArgumentException("No se encontro la donacion " + orderId);
        DonationOrder order = toOrder(orderId, row);
        if (order.storeId().isBlank()) throw new IllegalStateException("La donacion " + orderId + " no tiene storeId");
        if (order.creditId() != null && !order.creditId().isBlank()) {
            throw new IllegalStateException("La donacion " + orderId
                    + " ya tiene creditId; no se repetira la cancelacion");
        }
        repository.requested(order, execution.id().toString());

        execution.progress("CANCELLATION", "Cancelando donacion " + orderId, orderId, order.creditId(), null, base + span / 4);
        ApiResponse cancellation = api(logId, sequence, "CANCELLATION", "PATCH", cancelEndpoint(order), 1, orderId, order.storeId(),
                order.creditId(), () -> client.cancel(orderId, order.storeId(), credentials.cancellationAuthorization()));
        repository.cancellationAccepted(orderId, cancellation.statusCode());

        String creditId = order.creditId();
        int attempt = 0;
        while (creditId == null || creditId.isBlank()) {
            repository.waitingCredit(orderId);
            ensureRunning(execution);
            sleep();
            attempt++;
            execution.progress("CREDIT_ID_POLL", "Esperando creditId para " + orderId, orderId, null, null, base + span / 2);
            ApiResponse polled = api(logId, sequence, "CREDIT_ID_POLL", "POST", properties.getRetoolUrl(), attempt,
                    orderId, order.storeId(), null, () -> client.queryOrder(orderId, credentials.retoolApiKey()));
            JsonNode current = firstRow(polled.body());
            creditId = current == null ? null : text(current, "creditId");
            if (creditId == null || creditId.isBlank()) {
                log(logId, sequence, "INFO", "CREDIT_ID_POLL result=WAITING attempt=" + attempt,
                        orderId, order.storeId(), null);
            }
        }
        repository.creditFound(orderId, creditId);

        String creditStatus = null;
        attempt = 0;
        while (!"COMPLETED".equals(creditStatus)) {
            ensureRunning(execution);
            if (attempt > 0) sleep();
            attempt++;
            String currentCreditId = creditId;
            execution.progress("CREDIT_STATUS_POLL", "Verificando credito de " + orderId, orderId,
                    creditId, creditStatus, base + span * 3 / 4);
            ApiResponse credit = api(logId, sequence, "CREDIT_STATUS_POLL", "GET",
                    properties.getCreditUrl().replace("{creditId}", creditId), attempt, orderId, order.storeId(),
                    creditId, () -> client.credit(currentCreditId, credentials.creditAuthorization()));
            creditStatus = text(credit.body().path("creditStatus"), "description");
            execution.progress("CREDIT_STATUS_POLL", "Credito " + value(creditStatus) + " para " + orderId,
                    orderId, creditId, creditStatus, base + span * 3 / 4);
            if (isFailedCredit(creditStatus)) throw new IllegalStateException("El credito " + creditId + " termino en " + creditStatus);
            if (!"COMPLETED".equals(creditStatus)) log(logId, sequence, "INFO",
                    "CREDIT_STATUS_POLL result=WAITING attempt=" + attempt + " creditStatus=" + value(creditStatus),
                    orderId, order.storeId(), creditId);
        }
        repository.creditChecked(orderId, creditId, creditStatus, true);

        execution.addResult(new DonationExecution.OrderResult(orderId, order.storeId(), true, creditId, creditStatus, null));
        execution.progress("ORDER_COMPLETED", orderId + " cancelado y credito completado", orderId,
                creditId, creditStatus, (index + 1) * 100 / execution.total());
        log(logId, sequence, "INFO", "Pedido completado creditStatus=COMPLETED", orderId, order.storeId(), creditId);
    }

    private ApiResponse api(String logId, AtomicLong sequence, String stage, String method, String endpoint,
            int attempt, String orderId, String storeId, String creditId, ApiCall call) {
        long started = System.nanoTime();
        try {
            ApiResponse response = call.execute();
            log(logId, sequence, "INFO", stage + " method=" + method + " endpoint=" + endpoint
                    + " attempt=" + attempt + " status=" + response.statusCode() + " durationMs=" + elapsed(started)
                    + " result=SUCCESS", orderId, storeId, creditId);
            return response;
        } catch (RuntimeException exception) {
            int status = exception instanceof DonateCancellationClient.ApiException api ? api.statusCode() : 0;
            log(logId, sequence, "ERROR", stage + " method=" + method + " endpoint=" + endpoint
                    + " attempt=" + attempt + " status=" + (status == 0 ? "N/A" : status)
                    + " durationMs=" + elapsed(started) + " result=ERROR message=" + safeMessage(exception),
                    orderId, storeId, creditId);
            throw exception;
        }
    }

    private String createLog(UUID executionId, String operation) {
        LocalDateTime now = LocalDateTime.now();
        String date = now.format(LOG_DATE);
        String session = now.format(LOG_TIME) + "-" + executionId.toString().substring(0, 8);
        String file = now.format(LOG_TIME) + "-" + operation.toLowerCase().replace('_', '-') + ".jsonl";
        String id = "cancelar-donaciones/" + date + "/" + session + "/" + file;
        logs.create(id, "cancelar-donaciones", date, session, file, operation, List.of(), Instant.now());
        return id;
    }

    private void log(String id, AtomicLong sequence, String level, String message,
            String orderId, String storeId, String creditId) {
        Map<String, List<String>> identifiers = new java.util.LinkedHashMap<>();
        if (orderId != null && !orderId.isBlank()) identifiers.put("ORDER_ID", List.of(orderId));
        if (storeId != null && !storeId.isBlank()) identifiers.put("STORE_ID", List.of(storeId));
        if (creditId != null && !creditId.isBlank()) identifiers.put("CREDIT_ID", List.of(creditId));
        logs.append(id, sequence.incrementAndGet(), Instant.now(), level, message, identifiers, List.of());
    }

    private void ensureRunning(DonationExecution execution) { if (execution.cancellationRequested()) throw new CancellationRequested(); }
    private void sleep() {
        try { Thread.sleep(properties.getPollInterval()); }
        catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new CancellationRequested(); }
    }
    private String cancelEndpoint(DonationOrder order) { return properties.getCancelUrl().replace("{storeId}", order.storeId()).replace("{order}", order.orderId()); }
    private static boolean isFailedCredit(String status) { return status != null && List.of("FAILED", "CANCELLED", "CANCELED", "REJECTED").contains(status); }
    private static long elapsed(long started) { return (System.nanoTime() - started) / 1_000_000; }
    private static String value(String text) { return text == null || text.isBlank() ? "-" : text; }
    private static String safeMessage(Exception exception) { String message = exception.getMessage(); return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message; }
    private static List<String> distinct(List<String> values) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        if (values != null) values.stream().filter(value -> value != null && !value.isBlank()).map(String::trim).forEach(result::add);
        return List.copyOf(result);
    }
    private static DonationOrder toOrder(String requestedId, JsonNode row) {
        JsonNode amount = row.path("amount");
        if (amount.isMissingNode() || amount.isNull()) amount = row.path("paymentIntent").path("amount");
        String name = firstNonBlank(text(row, "customerName"), text(row.path("customer"), "name"),
                (text(row.path("customer"), "firstName") + " " + text(row.path("customer"), "lastName")).trim(),
                (text(row, "firstName") + " " + text(row, "lastName")).trim());
        return new DonationOrder(requestedId, text(row, "storeId"), text(row, "status"), nullable(text(row, "creditId")),
                date(row, "createdDate"), date(row, "updatedDate"), text(row, "marketIso"), text(row, "donationType"),
                name, amount.path("value").isNumber() ? amount.path("value").asLong() : null,
                text(amount, "currency"), amount.path("exponent").isNumber() ? amount.path("exponent").asInt() : null,
                null);
    }
    private static DonationOrder withCancellation(DonationOrder order, DonationCancellationRecord cancellation) {
        return new DonationOrder(order.orderId(), order.storeId(), order.status(), order.creditId(),
                order.createdDate(), order.updatedDate(), order.marketIso(), order.donationType(),
                order.customerName(), order.amountValue(), order.currency(), order.exponent(), cancellation);
    }

    public CreditReview reviewCredit(String orderId) {
        DonationCancellationRecord record = requiredRecord(orderId);
        if (record.creditId() == null || record.creditId().isBlank()) {
            throw new IllegalStateException("El pedido " + orderId + " no tiene creditId guardado");
        }
        String logId = createLog(UUID.randomUUID(), "REVIEW_DONATION_CREDIT");
        AtomicLong sequence = new AtomicLong();
        ApiResponse response = api(logId, sequence, "CREDIT_REVIEW", "GET",
                properties.getCreditUrl().replace("{creditId}", record.creditId()), 1, orderId,
                record.storeId(), record.creditId(), () -> client.credit(record.creditId(),
                        credentialsProvider.get().creditAuthorization()));
        String status = text(response.body().path("creditStatus"), "description");
        return new CreditReview(orderId, record.creditId(), status, Instant.now());
    }

    public DonationCancellationRecord updateCredit(String orderId, String creditId, String creditStatus) {
        DonationCancellationRecord record = requiredRecord(orderId);
        if (!java.util.Objects.equals(record.creditId(), creditId)) {
            throw new IllegalArgumentException("El creditId revisado no coincide con el guardado");
        }
        repository.creditChecked(orderId, creditId, creditStatus, true);
        return repository.find(orderId);
    }

    private DonationCancellationRecord requiredRecord(String orderId) {
        DonationCancellationRecord record = repository.find(orderId);
        if (record == null) throw new IllegalArgumentException("No existe historial de cancelacion para " + orderId);
        return record;
    }

    private void persistIncomplete(DonationExecution execution, String error) {
        if (execution.currentOrderId() == null) return;
        DonationCancellationRecord record = repository.find(execution.currentOrderId());
        if (record == null) return;
        if (record.cancellationAcceptedAt() != null || record.creditId() != null) {
            repository.reviewRequired(execution.currentOrderId(),
                    error + ". Revisa el creditId y actualiza su estado.");
        } else {
            repository.failed(execution.currentOrderId(), error);
        }
    }

    public record CreditReview(String orderId, String creditId, String creditStatus, Instant checkedAt) { }
    private static JsonNode firstRow(JsonNode root) {
        if (root == null || root.isMissingNode() || root.isNull() || root.isTextual()) return null;
        if (root.isArray()) return root.isEmpty() ? null : root.get(0);
        for (String field : List.of("body", "data", "results")) {
            JsonNode candidate = root.path(field);
            JsonNode row = firstRow(candidate);
            if (row != null) return row;
        }
        return null;
    }
    private static String date(JsonNode node, String field) { JsonNode value = node.path(field); return value.has("$date") ? value.path("$date").asText("") : value.asText(""); }
    private static String text(JsonNode node, String field) { JsonNode value = node.path(field); if (value.has("$numberLong")) value = value.path("$numberLong"); return value.isMissingNode() || value.isNull() ? "" : value.asText(); }
    private static String nullable(String value) { return value == null || value.isBlank() ? null : value; }
    private static String firstNonBlank(String... values) { for (String value : values) if (value != null && !value.isBlank()) return value; return ""; }
    @PreDestroy void close() { executor.shutdownNow(); }

    @FunctionalInterface private interface ApiCall { ApiResponse execute(); }
    private static final class CancellationRequested extends RuntimeException { }
}
