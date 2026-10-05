package com.inditex.sos.grids.application;

import com.inditex.sos.grids.domain.GridMarket;
import com.inditex.sos.grids.domain.GridTaskSession;
import com.inditex.sos.grids.domain.GridTaskSession.Operation;
import com.inditex.sos.grids.infrastructure.GridImporterClient;
import com.inditex.sos.grids.infrastructure.GridImporterClient.GridImporterException;
import com.inditex.sos.grids.web.GridCountsResponse;
import com.inditex.sos.logs.infrastructure.OperationalLogRepository;
import com.inditex.sos.reports.infrastructure.AuroraConnectionFactory;
import jakarta.annotation.PreDestroy;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class GridTaskService {
    private static final Logger LOGGER = LoggerFactory.getLogger(GridTaskService.class);
    private static final int BATCH_SIZE = 10;
    private static final int CONFLICT_RETRIES = 3;
    private static final long CONFLICT_RETRY_SECONDS = 30;
    private static final long CLEAN_SETTLE_SECONDS = 30;
    private static final Path LOG_ROOT = Path.of("logs", "descuadre-grids");
    private static final DateTimeFormatter LOG_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("HH-mm");
    private static final DateTimeFormatter LOG_FILE_TIME = DateTimeFormatter.ofPattern("HH-mm-ss-SSS");
    private final AuroraConnectionFactory connectionFactory;
    private final GridImporterClient importerClient;
    private final OperationalLogRepository logRepository;
    private final Map<UUID, GridTaskSession> sessions = new ConcurrentHashMap<>();
    private final AtomicBoolean operationRunning = new AtomicBoolean();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public GridTaskService(AuroraConnectionFactory connectionFactory, GridImporterClient importerClient,
                           OperationalLogRepository logRepository) {
        this.connectionFactory = connectionFactory;
        this.importerClient = importerClient;
        this.logRepository = logRepository;
    }

    public GridTaskSession createSession() {
        GridTaskSession session = new GridTaskSession();
        sessions.put(session.id(), session);
        return session;
    }

    public GridTaskSession find(UUID id) {
        GridTaskSession session = sessions.get(id);
        if (session == null) throw new GridSessionNotFoundException("Sesion de Descuadre Grids no encontrada");
        return session;
    }

    public synchronized GridTaskSession start(UUID id, Operation operation, List<GridMarket> markets) {
        GridTaskSession session = find(id);
        if (!operationRunning.compareAndSet(false, true)) {
            throw new GridOperationInProgressException("Ya hay una operacion de Descuadre Grids en curso");
        }
        try {
            if (operation == Operation.CLEAN && markets.isEmpty()) {
                throw new IllegalArgumentException("Selecciona al menos un mercado para lanzar el clean");
            }
            LocalDateTime operationStart = LocalDateTime.now();
            if (session.logDirectory() == null) session.setLogDirectory(createLogDirectory(session.id(), operationStart));
            session.start(operation, markets);
            if (operation == Operation.CUADRE) registerPersistentLog(session, operationStart);
            log(session, "INFO", operation == Operation.CUADRE
                    ? "Sesion operativa iniciada. Logs almacenados en H2"
                    : "Sesion operativa iniciada. Logs disponibles durante la ejecucion");
            executor.submit(() -> execute(session));
            return session;
        } catch (RuntimeException exception) {
            session.fail();
            operationRunning.set(false);
            throw exception;
        }
    }

    public GridCountsResponse counts() {
        return new GridCountsResponse(activeNotIndexedCount(), inactiveIndexedCount(),
                groupsWithoutActiveProductsCount());
    }

    public long activeNotIndexedCount() {
        return count("SELECT COUNT(1) FROM SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS pige "
                + "INNER JOIN SALESMANAGER.PRODUCT_ITX pi ON pige.PRODUCT_ID = pi.PRODUCT_ID "
                + "WHERE pi.PRODUCT_STATE = 'ACTIVE' AND pige.ENABLED = 0");
    }

    public long inactiveIndexedCount() {
        return count("SELECT COUNT(1) FROM SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS pige "
                + "INNER JOIN SALESMANAGER.PRODUCT_ITX pi ON pige.PRODUCT_ID = pi.PRODUCT_ID "
                + "WHERE pi.PRODUCT_STATE <> 'ACTIVE' AND pige.ENABLED = 1");
    }

    public long groupsWithoutActiveProductsCount() {
        return count("SELECT COUNT(1) FROM SALESMANAGER.PRODUCT_ITX_GROUP pig "
                + "INNER JOIN SALESMANAGER.GRID_ITX_GROUP_ELEMENTS gige "
                + "ON pig.PRODUCT_GROUP_ID = gige.PRODUCT_ITX_GROUP_PRODUCT_GROUP_ID "
                + "INNER JOIN SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS pige "
                + "ON pig.PRODUCT_GROUP_ID = pige.PRODUCT_GROUP_ID "
                + "WHERE NOT EXISTS (SELECT 1 FROM SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS sub_ge "
                + "JOIN SALESMANAGER.PRODUCT_ITX sub_p ON sub_ge.PRODUCT_ID = sub_p.PRODUCT_ID "
                + "WHERE sub_ge.PRODUCT_GROUP_ID = pig.PRODUCT_GROUP_ID AND sub_p.PRODUCT_STATE = 'ACTIVE')");
    }

    private long count(String sql) {
        try (Connection connection = connectionFactory.open(); Statement statement = connection.createStatement()) {
            return count(statement, sql);
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo obtener el conteo de grids", exception);
        }
    }

    private static long count(Statement statement, String sql) throws Exception {
        try (ResultSet result = statement.executeQuery(sql)) {
            return result.next() ? result.getLong(1) : 0L;
        }
    }

    private void execute(GridTaskSession session) {
        long started = System.nanoTime();
        try {
            if (session.operation() == Operation.CUADRE) runCuadre(session);
            else runClean(session, session.markets());
            log(session, "INFO", "Operacion completada en " + elapsedSeconds(started) + "s.");
            session.complete();
        } catch (Exception exception) {
            session.fail();
            log(session, "ERROR", "Operacion cancelada tras " + elapsedSeconds(started) + "s: "
                    + exception.getClass().getSimpleName() + " - " + safeMessage(exception));
        } finally {
            operationRunning.set(false);
        }
    }

    private void runCuadre(GridTaskSession session) throws Exception {
        log(session, "INFO", "=== EJECUTAR CUADRE iniciado ===");
        repairActiveProducts(session);
        disableInactiveProducts(session);
        removeGroupsWithoutActiveProducts(session);
        log(session, "INFO", "=== EJECUTAR CUADRE finalizado ===");
    }

    private void repairActiveProducts(GridTaskSession session) throws Exception {
        log(session, "INFO", "PASO 1 - Activos no indexados (ACTIVE + ENABLED=0)");
        String sql = "SELECT pige.PRODUCT_ID, pige.PRODUCT_GROUP_ID, pig.MERCHANT_STORE_MERCHANT_ID "
                + "FROM SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS pige "
                + "INNER JOIN SALESMANAGER.PRODUCT_ITX pi2 ON pige.PRODUCT_ID = pi2.PRODUCT_ID "
                + "INNER JOIN SALESMANAGER.PRODUCT_ITX_GROUP pig ON pige.PRODUCT_GROUP_ID = pig.PRODUCT_GROUP_ID "
                + "AND pi2.PRODUCT_STATE = 'ACTIVE' AND pige.ENABLED = 0";
        logSql(session, "SELECT activos no indexados", sql);
        List<ActiveRow> rows = new ArrayList<>();
        try (Connection connection = connectionFactory.open(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) rows.add(new ActiveRow(result.getLong(1), result.getLong(2), result.getLong(3)));
        }
        log(session, "INFO", "Encontrados " + rows.size() + " producto(s).");
        if (rows.isEmpty()) {
            log(session, "INFO", "Nada que corregir en este paso.");
            return;
        }

        Map<Long, List<Long>> products = new LinkedHashMap<>();
        Map<Long, List<Long>> groups = new LinkedHashMap<>();
        rows.forEach(row -> {
            products.computeIfAbsent(row.merchantId(), ignored -> new ArrayList<>()).add(row.productId());
            groups.computeIfAbsent(row.merchantId(), ignored -> new ArrayList<>()).add(row.groupId());
        });
        Map<Long, Integer> storeIds = new LinkedHashMap<>();
        products.keySet().forEach(merchant -> storeIds.put(merchant,
                GridMarket.externalStoreIdForMerchant(merchant)));
        List<Long> allProductIds = rows.stream().map(ActiveRow::productId).distinct().toList();
        logIds(session, "INFO", "PRODUCT_ID detectados: " + allProductIds, "PRODUCT_ID", allProductIds);
        for (Map.Entry<Long, List<Long>> entry : products.entrySet()) {
            int storeId = storeIds.get(entry.getKey());
            List<Long> productIds = entry.getValue().stream().distinct().toList();
            List<Long> groupIds = groups.get(entry.getKey()).stream().distinct().toList();
            log(session, "INFO", ">> Merchant " + entry.getKey() + " (externalStoreId=" + storeId + ")",
                    Map.of("MERCHANT_ID", strings(List.of(entry.getKey())),
                            "EXTERNAL_STORE_ID", strings(List.of((long) storeId))));
            logIds(session, "INFO", "Productos a indexar: " + productIds, "PRODUCT_ID", productIds);
            logIds(session, "INFO", "Grupos a indexar: " + groupIds, "PRODUCT_GROUP_ID", groupIds);
            update("UPDATE SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS SET ENABLED = 1 WHERE PRODUCT_ID IN ("
                    + ids(productIds) + ")", session, "productos activados");
            try {
                indexBatches(session, "index-by-id-list", productIds,
                        batch -> importerClient.indexProducts(storeId, batch));
                indexBatches(session, "index-groups-by-id-list", groupIds,
                        batch -> importerClient.indexGroups(storeId, batch));
            } catch (Exception exception) {
                update("UPDATE SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS SET ENABLED = 0 WHERE PRODUCT_ID IN ("
                        + ids(productIds) + ")", session, "productos restaurados tras fallo de Importer");
                throw exception;
            }
        }
    }

    private void disableInactiveProducts(GridTaskSession session) throws Exception {
        log(session, "INFO", "PASO 2 - No activos indexados (NOT ACTIVE + ENABLED=1)");
        String sql = "SELECT pige.PRODUCT_ID FROM SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS pige "
                + "INNER JOIN SALESMANAGER.PRODUCT_ITX pi2 ON pige.PRODUCT_ID = pi2.PRODUCT_ID "
                + "WHERE pi2.PRODUCT_STATE <> 'ACTIVE' AND pige.ENABLED = 1";
        logSql(session, "SELECT no activos indexados", sql);
        List<Long> ids = queryIds(sql, "PRODUCT_ID");
        log(session, "INFO", "Encontrados " + ids.size() + " producto(s).");
        if (ids.isEmpty()) {
            log(session, "INFO", "Nada que corregir en este paso.");
            return;
        }
        logIds(session, "INFO", "PRODUCT_ID a desactivar: " + ids, "PRODUCT_ID", ids);
        update("UPDATE SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS SET ENABLED = 0 WHERE PRODUCT_ID IN ("
                + ids(ids) + ")", session, "productos desactivados");
    }

    private void removeGroupsWithoutActiveProducts(GridTaskSession session) throws Exception {
        log(session, "INFO", "PASO 3 - Grupos sin productos activos en grids");
        String groupsSql = "SELECT DISTINCT pige.PRODUCT_GROUP_ID FROM SALESMANAGER.PRODUCT_ITX_GROUP pig "
                + "INNER JOIN SALESMANAGER.GRID_ITX_GROUP_ELEMENTS gige ON pig.PRODUCT_GROUP_ID = gige.PRODUCT_ITX_GROUP_PRODUCT_GROUP_ID "
                + "INNER JOIN SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS pige ON pig.PRODUCT_GROUP_ID = pige.PRODUCT_GROUP_ID "
                + "WHERE NOT EXISTS (SELECT 1 FROM SALESMANAGER.PRODUCT_ITX_GROUP_ELEMENTS sub_ge "
                + "JOIN SALESMANAGER.PRODUCT_ITX sub_p ON sub_ge.PRODUCT_ID = sub_p.PRODUCT_ID "
                + "WHERE sub_ge.PRODUCT_GROUP_ID = pig.PRODUCT_GROUP_ID AND sub_p.PRODUCT_STATE = 'ACTIVE')";
        logSql(session, "SELECT grupos sin productos activos", groupsSql);
        List<Long> groups = queryIds(groupsSql, "PRODUCT_GROUP_ID");
        log(session, "INFO", "Encontrados " + groups.size() + " grupo(s).");
        if (groups.isEmpty()) {
            log(session, "INFO", "Nada que borrar en GRID_ITX_GROUP_ELEMENTS.");
            return;
        }
        logIds(session, "INFO", "PRODUCT_GROUP_ID detectados: " + groups, "PRODUCT_GROUP_ID", groups);
        String elementSql = "SELECT ID FROM SALESMANAGER.GRID_ITX_GROUP_ELEMENTS "
                + "WHERE PRODUCT_ITX_GROUP_PRODUCT_GROUP_ID IN (" + ids(groups) + ")";
        logSql(session, "SELECT elementos de grid a borrar", elementSql);
        List<Long> elements = queryIds(elementSql, "ID");
        log(session, "INFO", "IDs de GRID_ITX_GROUP_ELEMENTS a borrar: " + elements.size());
        if (elements.isEmpty()) {
            log(session, "INFO", "No se encontraron entradas para esos grupos.");
            return;
        }
        logIds(session, "INFO", "GRID_ITX_GROUP_ELEMENTS.ID detectados: " + elements,
                "GRID_ELEMENT_ID", elements);
        update("DELETE FROM SALESMANAGER.GRID_ITX_GROUP_ELEMENTS WHERE ID IN ("
                + ids(elements) + ")", session, "elementos de grid eliminados");
    }

    private void runClean(GridTaskSession session, List<GridMarket> markets) throws Exception {
        log(session, "INFO", "=== LANZAR CLEAN iniciado para " + markets.size() + " mercado(s) ===");
        for (GridMarket market : markets) {
            log(session, "INFO", ">> Store " + market.externalStoreId() + " (" + market.name()
                    + " / " + market.storeName() + ")", Map.of("EXTERNAL_STORE_ID",
                    strings(List.of((long) market.externalStoreId()))));
            log(session, "INFO", "[clean-product-index] Iniciando (timeout 60 min)...");
            String productResponse = importerClient.cleanProducts(market.externalStoreId()).trim();
            log(session, "INFO", "[clean-product-index] Respuesta: " + productResponse);
            if (!"ok".equalsIgnoreCase(productResponse)) {
                log(session, "WARN", "[clean-product-index] Respuesta inesperada; se omite clean-group-index.");
                continue;
            }
            log(session, "INFO", "[clean-product-index] OK");
            log(session, "INFO", "Esperando " + CLEAN_SETTLE_SECONDS
                    + "s antes de clean-group-index para evitar solapamientos.");
            TimeUnit.SECONDS.sleep(CLEAN_SETTLE_SECONDS);
            log(session, "INFO", "[clean-group-index] Iniciando (timeout 60 min)...");
            String groupResponse = importerClient.cleanGroups(market.externalStoreId()).trim();
            log(session, "INFO", "[clean-group-index] Respuesta: " + groupResponse);
            if ("ok".equalsIgnoreCase(groupResponse)) log(session, "INFO", "[clean-group-index] OK");
            else log(session, "WARN", "[clean-group-index] Respuesta inesperada.");
        }
        log(session, "INFO", "=== LANZAR CLEAN finalizado ===");
    }

    private List<Long> queryIds(String sql, String column) throws Exception {
        List<Long> result = new ArrayList<>();
        try (Connection connection = connectionFactory.open(); Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(sql)) {
            while (rows.next()) result.add(rows.getLong(column));
        }
        return result;
    }

    private void update(String sql, GridTaskSession session, String label) throws Exception {
        logSql(session, "DML", sql);
        log(session, "INFO", "Ejecutando transaccion para " + label + "...");
        try (Connection connection = connectionFactory.open()) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                int affected = statement.executeUpdate(sql);
                connection.commit();
                log(session, "INFO", affected + " " + label + ". Commit realizado.");
            } catch (Exception exception) {
                connection.rollback();
                log(session, "ERROR", "ROLLBACK realizado para " + label + ": " + safeMessage(exception));
                throw exception;
            }
        }
    }

    private void indexBatches(GridTaskSession session, String endpoint, List<Long> values, ImportCall call)
            throws Exception {
        List<Long> uniqueValues = values.stream().distinct().toList();
        int total = (uniqueValues.size() + BATCH_SIZE - 1) / BATCH_SIZE;
        for (int from = 0, number = 1; from < uniqueValues.size(); from += BATCH_SIZE, number++) {
            List<Long> batch = uniqueValues.subList(from, Math.min(from + BATCH_SIZE, uniqueValues.size()));
            for (int attempt = 1; ; attempt++) {
                try {
                    log(session, "INFO", endpoint + " lote " + number + "/" + total
                            + " (" + batch.size() + " IDs)");
                    String identifierType = endpoint.startsWith("index-groups")
                            ? "PRODUCT_GROUP_ID" : "PRODUCT_ID";
                    logIds(session, "INFO", endpoint + " IDs enviados: " + batch, identifierType, batch);
                    String response = call.execute(batch).trim();
                    log(session, "INFO", endpoint + " lote " + number + "/" + total
                            + " respuesta: " + response);
                    if (!"ok".equalsIgnoreCase(response)) {
                        throw new IllegalStateException(endpoint + " devolvio una respuesta inesperada: " + response);
                    }
                    log(session, "INFO", endpoint + " lote " + number + "/" + total + " OK");
                    break;
                } catch (GridImporterException exception) {
                    if (exception.statusCode() != 409 || attempt > CONFLICT_RETRIES) throw exception;
                    log(session, "WARN", endpoint + " ocupado (HTTP 409). Reintento " + attempt + "/"
                            + CONFLICT_RETRIES + " en " + CONFLICT_RETRY_SECONDS + "s.");
                    TimeUnit.SECONDS.sleep(CONFLICT_RETRY_SECONDS);
                }
            }
        }
    }

    private void logSql(GridTaskSession session, String label, String sql) {
        log(session, "INFO", label + " SQL: " + sql + ";");
    }

    private static long elapsedSeconds(long startedNanos) {
        return TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedNanos);
    }

    private void log(GridTaskSession session, String level, String message) {
        log(session, level, message, Map.of());
    }

    private void logIds(GridTaskSession session, String level, String message,
                        String identifierType, List<Long> values) {
        log(session, level, message, Map.of(identifierType, strings(values)));
    }

    private void log(GridTaskSession session, String level, String message,
                     Map<String, List<String>> identifiers) {
        long sequence = session.addLog(level, message, identifiers);
        if (session.operation() != Operation.CUADRE || session.operationLogFile() == null) return;
        try {
            logRepository.append(logId(logFile(session)), sequence, java.time.Instant.now(), level, message, identifiers,
                    session.markets().stream().map(GridMarket::name).toList());
        } catch (RuntimeException exception) {
            session.setOperationLogFile(null);
            LOGGER.error("No se pudo persistir el log del cuadre {}", session.id(), exception);
        }
    }

    private void registerPersistentLog(GridTaskSession session, LocalDateTime operationStart) {
        Path operationLogFile = createOperationLogFile(session, operationStart);
        try {
            logRepository.create(logId(operationLogFile), "descuadre-grids",
                    operationStart.format(LOG_DATE), session.logDirectory().getFileName().toString(),
                    operationLogFile.getFileName().toString(), session.operation().name(),
                    session.markets().stream().map(GridMarket::name).toList(), java.time.Instant.now());
            session.setOperationLogFile(operationLogFile);
        } catch (RuntimeException exception) {
            LOGGER.error("No se pudo crear el log persistente del cuadre {}", session.id(), exception);
        }
    }

    private static List<String> strings(List<Long> values) {
        return values.stream().map(String::valueOf).toList();
    }

    private Path logFile(GridTaskSession session) {
        return session.operationLogFile();
    }

    private static Path createOperationLogFile(GridTaskSession session, LocalDateTime operationStart) {
        String prefix = operationStart.format(LOG_FILE_TIME) + "-" + session.operation().name().toLowerCase();
        return session.logDirectory().resolve(prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + ".jsonl");
    }

    private static String ids(List<Long> values) {
        return values.stream().distinct().map(String::valueOf).collect(Collectors.joining(","));
    }

    private static String safeMessage(Exception exception) {
        return exception.getMessage() == null || exception.getMessage().isBlank()
                ? exception.getClass().getSimpleName() : exception.getMessage();
    }

    private static Path createLogDirectory(UUID sessionId, LocalDateTime now) {
        return LOG_ROOT.resolve(now.toLocalDate().format(LOG_DATE))
                .resolve(now.toLocalTime().format(LOG_TIME) + "-" + sessionId.toString().substring(0, 8));
    }

    private static String logId(Path path) {
        String value = path.toString().replace('\\', '/');
        return value.startsWith("logs/") ? value.substring(5) : value;
    }

    @PreDestroy
    void close() { executor.shutdownNow(); }

    private record ActiveRow(long productId, long groupId, long merchantId) { }
    @FunctionalInterface private interface ImportCall { String execute(List<Long> ids) throws Exception; }
}
