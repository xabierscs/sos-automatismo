package com.inditex.sos.postsales.application;

import com.inditex.sos.config.PostSalesReconciliationProperties;
import com.inditex.sos.postsales.domain.PostSalesResult;
import com.inditex.sos.postsales.domain.PostSalesRow;
import com.inditex.sos.postsales.infrastructure.PostSalesWorkbookWriter;
import com.inditex.sos.postsales.infrastructure.RetoolPostSalesClient;
import com.inditex.sos.postsales.infrastructure.RetoolPostSalesClient.MongoOrder;
import com.inditex.sos.reports.infrastructure.AuroraConnectionFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.stereotype.Component;

@Component
public class PostSalesReconciliationRunner {
    private static final String SQL = """
            SELECT DISTINCT oicg.ORDER_ITEM_GRP_SELLER_ITEM_GROUP_ID AS ORDER_ID,
                oi.ORDER_ID AS GROUP_ORDER_ID, oi.DATE_CREATED, oicg.GRP_STATE AS ORDER_STATUS, ms.STORE_CODE
            FROM SALESMANAGER.PRODUCT_ITX pi
            INNER JOIN SALESMANAGER.ORDER_ITX_ITEM oii ON oii.PRODUCT_ITX_PRODUCT_ID = pi.PRODUCT_ID
            INNER JOIN SALESMANAGER.ORDER_ITX oi ON oi.ORDER_ID = oii.ORDER_ITX_ID
            INNER JOIN SALESMANAGER.CUSTOMER_ITX ci ON oi.CUSTOMER_ID = ci.CUSTOMER_ID
            INNER JOIN SALESMANAGER.ORDER_ITX_CUSTOMER_GROUP oicg
                ON oicg.ORDER_ITEM_GRP_SELLER_ITEM_GROUP_ID = oii.ORDER_ITEM_GROUP_ITX_ID
            LEFT JOIN SALESMANAGER.MERCHANT_STORE ms ON pi.MERCHANT_ID = ms.MERCHANT_ID
            WHERE oi.ORDER_STATE NOT IN ('PENDING_PAYMENT', 'SHOPPING_CART_ALREADY_COMPLETE')
              AND oi.DATE_CREATED > '2023-09-06 20:00:00'
              AND oicg.ORDER_ITEM_GRP_SELLER_ITEM_GROUP_ID NOT LIKE '9%'
            ORDER BY oi.DATE_CREATED DESC
            """;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HHmmss");
    private final AuroraConnectionFactory connectionFactory;
    private final RetoolPostSalesClient retoolClient;
    private final PostSalesWorkbookWriter writer;
    private final PostSalesReconciliationProperties properties;

    public PostSalesReconciliationRunner(AuroraConnectionFactory connectionFactory, RetoolPostSalesClient retoolClient,
            PostSalesWorkbookWriter writer, PostSalesReconciliationProperties properties) {
        this.connectionFactory = connectionFactory;
        this.retoolClient = retoolClient;
        this.writer = writer;
        this.properties = properties;
    }

    public PostSalesResult run(Progress progress) {
        Path target = reserveTarget();
        try {
            progress.update("SQL", "Extrayendo pedidos de Venta", 0, 8);
            List<SqlOrder> sql = fetchSql();
            progress.update("MONGO_COUNT", "Contando pedidos de Postventa", sql.size(), 25);
            int mongoTotal = retoolClient.count();
            List<MongoOrder> mongo = fetchMongo(mongoTotal, progress, sql.size());
            progress.update("RECONCILING", "Cruzando pedidos por ORDER_ID", sql.size() + mongo.size(), 78);
            List<PostSalesRow> rows = reconcile(sql, mongo);
            progress.update("WRITING_XLSX", "Escribiendo cuadre XLSX", rows.size(), 90);
            writer.write(rows, target);
            return result(rows, target);
        } catch (SQLException | IOException exception) {
            delete(target);
            throw new IllegalStateException("No se pudo generar el Cuadre Postventa", exception);
        } catch (RuntimeException exception) {
            delete(target);
            throw exception;
        }
    }

    private List<SqlOrder> fetchSql() throws SQLException {
        List<SqlOrder> rows = new ArrayList<>();
        try (Connection connection = connectionFactory.open();
                Statement statement = connection.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
            statement.setFetchSize(Integer.MIN_VALUE);
            try (ResultSet result = statement.executeQuery(SQL)) {
                while (result.next()) rows.add(new SqlOrder(result.getString("ORDER_ID"), result.getString("GROUP_ORDER_ID"),
                        result.getString("DATE_CREATED"), result.getString("ORDER_STATUS"), result.getString("STORE_CODE")));
            }
        }
        return rows;
    }

    private List<MongoOrder> fetchMongo(int total, Progress progress, int sqlRows) {
        int pages = (total + properties.getPageSize() - 1) / properties.getPageSize();
        List<MongoOrder> rows = new ArrayList<>(total);
        try (var executor = Executors.newFixedThreadPool(properties.getConcurrency())) {
            for (int start = 0; start < pages; start += properties.getConcurrency()) {
                int end = Math.min(start + properties.getConcurrency(), pages);
                List<Future<List<MongoOrder>>> futures = new ArrayList<>();
                for (int page = start; page < end; page++) {
                    int skip = page * properties.getPageSize();
                    futures.add(executor.submit(() -> retoolClient.page(skip)));
                }
                for (Future<List<MongoOrder>> future : futures) {
                    try { rows.addAll(future.get()); }
                    catch (Exception exception) { throw new IllegalStateException("Falló la paginación de Postventa", exception); }
                }
                int percent = total == 0 ? 70 : 30 + (int) (40L * rows.size() / total);
                progress.update("MONGO", "Recuperados " + rows.size() + " de " + total + " pedidos de Postventa",
                        sqlRows + rows.size(), Math.min(70, percent));
            }
        }
        return rows;
    }

    static List<PostSalesRow> reconcile(List<SqlOrder> sqlRows, List<MongoOrder> mongoRows) {
        Map<String, MongoOrder> mongo = new LinkedHashMap<>();
        mongoRows.forEach(row -> mongo.put(row.orderId(), row));
        List<PostSalesRow> result = new ArrayList<>();
        for (SqlOrder sql : sqlRows) {
            MongoOrder match = mongo.remove(sql.orderId());
            if (match == null) {
                result.add(new PostSalesRow(sql.orderId(), sql.groupOrderId(), sql.createdAt(), sql.status(), sql.storeCode(),
                        "", "", "", "", "SOLO EN SQL", "SOLO EN SQL"));
            } else {
                result.add(new PostSalesRow(sql.orderId(), sql.groupOrderId(), sql.createdAt(), sql.status(), sql.storeCode(),
                        match.orderId(), match.groupOrderId(), match.placedAt(), match.status(), "CUADRADO",
                        equivalent(sql.status(), match.status()) ? "OK" : "Revisar SIEMPRE"));
            }
        }
        mongo.values().forEach(row -> result.add(new PostSalesRow(row.orderId(), "", "", "", "", row.orderId(),
                row.groupOrderId(), row.placedAt(), row.status(), "SOLO EN MONGO", "SOLO EN MONGO")));
        return result;
    }

    static boolean equivalent(String sql, String mongo) {
        String left = normalize(sql);
        String right = normalize(mongo);
        return switch (left) {
            case "CANCELLED", "AUTO_CANCELLED" -> right.equals("CANCELLED");
            case "DELIVERED" -> right.equals("DELIVERED");
            case "DISPUTED" -> right.equals("IN_DISPUTE");
            case "IN_TRANSIT" -> right.equals("IN_TRANSIT");
            case "INCIDENCE_IN_TRANSIT" -> right.equals("INCIDENCE");
            case "IN_DROP_POINT" -> right.equals("IN_DROP_POINT");
            case "PENDING_SHIPPING" -> right.equals("CREATED");
            case "PAID", "READY_TO_SELLER_PAYMENT" -> List.of("ACCEPTED", "LOST", "REJECTED").contains(right);
            case "LOST_READY_TO_SELLER_PAYMENT" -> right.equals("LOST");
            case "REJECTED" -> right.equals("REJECTED");
            case "SENT", "SENT_AND_CHARGED" -> right.equals("SHIPPED");
            default -> false;
        };
    }

    private PostSalesResult result(List<PostSalesRow> rows, Path target) {
        long totalSql = rows.stream().filter(row -> !"SOLO EN MONGO".equals(row.result())).count();
        long totalMongo = rows.stream().filter(row -> !"SOLO EN SQL".equals(row.result())).count();
        long matched = rows.stream().filter(row -> "CUADRADO".equals(row.result())).count();
        long onlySql = rows.stream().filter(row -> "SOLO EN SQL".equals(row.result())).count();
        long onlyMongo = rows.stream().filter(row -> "SOLO EN MONGO".equals(row.result())).count();
        long review = rows.stream().filter(row -> "Revisar SIEMPRE".equals(row.caseName())).count();
        return new PostSalesResult(UUID.randomUUID().toString(), target.getFileName().toString(), target, rows.size(),
                totalSql, totalMongo, matched, onlySql, onlyMongo, review,
                totalSql == 0 ? 0 : 100.0 * matched / totalSql);
    }

    private static Path reserveTarget() {
        Path directory = Path.of("result/cuadre-postventa").toAbsolutePath().normalize();
        try {
            Files.createDirectories(directory);
            LocalDateTime now = LocalDateTime.now();
            String prefix = now.format(DATE) + " - cuadre-venta-postventa";
            Path target = directory.resolve(prefix + ".xlsx");
            if (!Files.exists(target)) return target;
            target = directory.resolve(prefix + "_" + now.format(TIME) + ".xlsx");
            int suffix = 2;
            while (Files.exists(target)) target = directory.resolve(prefix + "_" + now.format(TIME) + "_" + suffix++ + ".xlsx");
            return target;
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo preparar result/cuadre-postventa", exception);
        }
    }

    private static String normalize(String value) { return value == null ? "" : value.trim().toUpperCase(Locale.ROOT); }
    private static void delete(Path target) { try { Files.deleteIfExists(target); } catch (IOException ignored) { } }
    public record SqlOrder(String orderId, String groupOrderId, String createdAt, String status, String storeCode) { }
    @FunctionalInterface public interface Progress { void update(String stage, String message, long rows, Integer percent); }
}
