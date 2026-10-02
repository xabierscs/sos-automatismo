package com.inditex.sos.donations;

import com.inditex.sos.config.DonateCancellationProperties;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Repository;

@Repository
public class DonationCancellationRepository {
    public static final String REQUESTED = "REQUESTED";
    public static final String CANCELLATION_ACCEPTED = "CANCELLATION_ACCEPTED";
    public static final String WAITING_CREDIT_ID = "WAITING_CREDIT_ID";
    public static final String VERIFYING_CREDIT = "VERIFYING_CREDIT";
    public static final String REVIEW_REQUIRED = "REVIEW_REQUIRED";
    public static final String COMPLETED = "COMPLETED";
    public static final String FAILED = "FAILED";

    private final JdbcTemplate jdbc;

    public DonationCancellationRepository(DonateCancellationProperties properties) {
        this.jdbc = new JdbcTemplate(dataSource(properties.getDatabasePath()));
    }

    private static DataSource dataSource(String databasePath) {
        Path path = Path.of(databasePath).toAbsolutePath().normalize();
        try {
            if (path.getParent() != null) Files.createDirectories(path.getParent());
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo crear el directorio H2 de Cancelar Donaciones", exception);
        }
        DriverManagerDataSource source = new DriverManagerDataSource();
        source.setDriverClassName("org.h2.Driver");
        source.setUrl("jdbc:h2:file:" + path.toString().replace('\\', '/')
                + ";DB_CLOSE_ON_EXIT=FALSE;AUTO_SERVER=FALSE");
        source.setUsername("sa");
        source.setPassword("");
        return source;
    }

    @PostConstruct
    public void initialize() {
        jdbc.execute("CREATE TABLE IF NOT EXISTS DONATION_CANCELLATION ("
                + "ORDER_ID VARCHAR(32) PRIMARY KEY,STORE_ID VARCHAR(32) NOT NULL,MARKET_ISO VARCHAR(16) NOT NULL,"
                + "DONATION_TYPE VARCHAR(32) NOT NULL,DONATION_STATUS VARCHAR(64) NOT NULL,"
                + "DONATION_CREATED_DATE VARCHAR(64) NOT NULL,DONATION_UPDATED_DATE VARCHAR(64) NOT NULL,"
                + "OPERATION_STATUS VARCHAR(64) NOT NULL,CANCELLATION_HTTP_STATUS INT,CREDIT_ID VARCHAR(128),"
                + "CREDIT_STATUS VARCHAR(64),MESSAGE VARCHAR(2000) NOT NULL,EXECUTION_ID VARCHAR(64) NOT NULL,"
                + "REQUESTED_AT TIMESTAMP WITH TIME ZONE NOT NULL,CANCELLATION_ACCEPTED_AT TIMESTAMP WITH TIME ZONE,"
                + "CREDIT_FOUND_AT TIMESTAMP WITH TIME ZONE,CREDIT_VERIFIED_AT TIMESTAMP WITH TIME ZONE,"
                + "LAST_CREDIT_CHECK_AT TIMESTAMP WITH TIME ZONE,UPDATED_AT TIMESTAMP WITH TIME ZONE NOT NULL)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS IDX_DONATION_CANCELLATION_STATUS "
                + "ON DONATION_CANCELLATION(OPERATION_STATUS,UPDATED_AT)");
        jdbc.update("UPDATE DONATION_CANCELLATION SET OPERATION_STATUS=?,MESSAGE=?,UPDATED_AT=? "
                        + "WHERE OPERATION_STATUS IN (?,?,?,?)",
                REVIEW_REQUIRED, "La ejecucion se interrumpio. Revisa el creditId y actualiza su estado.", Instant.now(),
                REQUESTED, CANCELLATION_ACCEPTED, WAITING_CREDIT_ID, VERIFYING_CREDIT);
    }

    public void requested(DonationOrder order, String executionId) {
        Instant now = Instant.now();
        jdbc.update("MERGE INTO DONATION_CANCELLATION(ORDER_ID,STORE_ID,MARKET_ISO,DONATION_TYPE,DONATION_STATUS,DONATION_CREATED_DATE,DONATION_UPDATED_DATE,"
                        + "OPERATION_STATUS,CANCELLATION_HTTP_STATUS,CREDIT_ID,CREDIT_STATUS,MESSAGE,EXECUTION_ID,"
                        + "REQUESTED_AT,CANCELLATION_ACCEPTED_AT,CREDIT_FOUND_AT,CREDIT_VERIFIED_AT,LAST_CREDIT_CHECK_AT,UPDATED_AT) "
                        + "KEY(ORDER_ID) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                order.orderId(), value(order.storeId()), value(order.marketIso()), value(order.donationType()),
                value(order.status()), value(order.createdDate()), value(order.updatedDate()), REQUESTED, null, nullable(order.creditId()), null,
                "Cancelacion solicitada", executionId, now, null,
                order.creditId() == null ? null : now, null, null, now);
    }

    public void cancellationAccepted(String orderId, int httpStatus) {
        update(orderId, CANCELLATION_ACCEPTED, "Cancelacion aceptada por la API", httpStatus, null, null,
                "CANCELLATION_ACCEPTED_AT");
    }

    public void waitingCredit(String orderId) {
        update(orderId, WAITING_CREDIT_ID, "Cancelacion aceptada; esperando creditId", null, null, null, null);
    }

    public void creditFound(String orderId, String creditId) {
        update(orderId, VERIFYING_CREDIT, "creditId obtenido; verificando credito", null, creditId, null,
                "CREDIT_FOUND_AT");
    }

    public void creditChecked(String orderId, String creditId, String creditStatus, boolean saveStatus) {
        Instant now = Instant.now();
        String status = "COMPLETED".equals(creditStatus) ? COMPLETED : REVIEW_REQUIRED;
        String message = "COMPLETED".equals(creditStatus)
                ? "Credito verificado correctamente"
                : "Credito " + value(creditStatus) + ". Revisa el creditId y actualiza su estado.";
        if (saveStatus) {
            jdbc.update("UPDATE DONATION_CANCELLATION SET OPERATION_STATUS=?,CREDIT_ID=?,CREDIT_STATUS=?,MESSAGE=?,"
                            + "LAST_CREDIT_CHECK_AT=?,CREDIT_VERIFIED_AT=?,UPDATED_AT=? WHERE ORDER_ID=?",
                    status, creditId, nullable(creditStatus), message, now,
                    "COMPLETED".equals(creditStatus) ? now : null, now, orderId);
        }
    }

    public void reviewRequired(String orderId, String message) {
        jdbc.update("UPDATE DONATION_CANCELLATION SET OPERATION_STATUS=?,MESSAGE=?,UPDATED_AT=? WHERE ORDER_ID=?",
                REVIEW_REQUIRED, message, Instant.now(), orderId);
    }

    public void failed(String orderId, String message) {
        jdbc.update("UPDATE DONATION_CANCELLATION SET OPERATION_STATUS=?,MESSAGE=?,UPDATED_AT=? WHERE ORDER_ID=?",
                FAILED, message, Instant.now(), orderId);
    }

    public DonationCancellationRecord find(String orderId) {
        List<DonationCancellationRecord> rows = jdbc.query("SELECT * FROM DONATION_CANCELLATION WHERE ORDER_ID=?",
                (rs, row) -> map(rs), orderId);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public void reconcileCredit(String orderId, String creditId) {
        DonationCancellationRecord record = find(orderId);
        if (record == null || creditId == null || creditId.isBlank() || creditId.equals(record.creditId())) return;
        creditFound(orderId, creditId);
        reviewRequired(orderId, "Se recupero el creditId tras una interrupcion. Revisalo y actualiza su estado.");
    }

    private void update(String orderId, String operationStatus, String message, Integer httpStatus,
            String creditId, String creditStatus, String timestampColumn) {
        Instant now = Instant.now();
        StringBuilder sql = new StringBuilder("UPDATE DONATION_CANCELLATION SET OPERATION_STATUS=?,MESSAGE=?,UPDATED_AT=?");
        java.util.ArrayList<Object> values = new java.util.ArrayList<>(List.of(operationStatus, message, now));
        if (httpStatus != null) { sql.append(",CANCELLATION_HTTP_STATUS=?"); values.add(httpStatus); }
        if (creditId != null) { sql.append(",CREDIT_ID=?"); values.add(creditId); }
        if (creditStatus != null) { sql.append(",CREDIT_STATUS=?"); values.add(creditStatus); }
        if (timestampColumn != null) { sql.append(',').append(timestampColumn).append("=?"); values.add(now); }
        sql.append(" WHERE ORDER_ID=?"); values.add(orderId);
        jdbc.update(sql.toString(), values.toArray());
    }

    private static DonationCancellationRecord map(ResultSet rs) throws SQLException {
        return new DonationCancellationRecord(rs.getString("ORDER_ID"), rs.getString("STORE_ID"),
                rs.getString("MARKET_ISO"), rs.getString("DONATION_TYPE"), rs.getString("DONATION_STATUS"),
                rs.getString("DONATION_CREATED_DATE"), rs.getString("DONATION_UPDATED_DATE"),
                rs.getString("OPERATION_STATUS"), (Integer) rs.getObject("CANCELLATION_HTTP_STATUS"),
                rs.getString("CREDIT_ID"), rs.getString("CREDIT_STATUS"), rs.getString("MESSAGE"),
                rs.getString("EXECUTION_ID"), instant(rs, "REQUESTED_AT"), instant(rs, "CANCELLATION_ACCEPTED_AT"),
                instant(rs, "CREDIT_FOUND_AT"), instant(rs, "CREDIT_VERIFIED_AT"),
                instant(rs, "LAST_CREDIT_CHECK_AT"), instant(rs, "UPDATED_AT"));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        java.time.OffsetDateTime value = rs.getObject(column, java.time.OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
    private static String value(String value) { return value == null ? "" : value; }
    private static String nullable(String value) { return value == null || value.isBlank() ? null : value; }
}
