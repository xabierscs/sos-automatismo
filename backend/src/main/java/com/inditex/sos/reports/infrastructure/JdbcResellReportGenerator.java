package com.inditex.sos.reports.infrastructure;

import com.inditex.sos.reports.application.ReportGenerator;
import com.inditex.sos.reports.domain.ReportFile;
import com.inditex.sos.reports.domain.ReportType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class JdbcResellReportGenerator implements ReportGenerator {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HHmmss");
    private static final Set<String> PRODUCT_TEXT = Set.of("SKU");
    private static final Set<String> ORDER_TEXT = Set.of("ORDER_ID", "GROUP_ORDER_ID", "PRODUCT_PRICE", "ORDER_TOTAL",
            "ORDER_FEES_TOTAL", "ORDER_SHIPPING_TOTAL", "ORDER_TAX_TOTAL", "ORDER_TAX_FEES_TOTAL", "ORDER_TAX_SHIPPING_TOTAL");
    private final AuroraConnectionFactory connectionFactory;
    private final XlsxReportWriter writer;
    private final Clock clock;
    private final Path workingDirectory;

    @Autowired
    public JdbcResellReportGenerator(AuroraConnectionFactory connectionFactory, XlsxReportWriter writer) {
        this(connectionFactory, writer, Clock.systemDefaultZone(), Path.of(""));
    }

    JdbcResellReportGenerator(AuroraConnectionFactory connectionFactory, XlsxReportWriter writer, Clock clock, Path workingDirectory) {
        this.connectionFactory = connectionFactory;
        this.writer = writer;
        this.clock = clock;
        this.workingDirectory = workingDirectory;
    }

    @Override
    public ReportFile generate(ReportType type, ProgressListener progress) {
        if (type == ReportType.AMBOS) throw new IllegalArgumentException("AMBOS debe coordinarse como dos informes");
        Path target = reserveTarget(type);
        progress.update("CONNECTING", "Abriendo conexión JDBC exclusiva", 0, 5);
        try (Connection connection = connectionFactory.open();
             Statement statement = connection.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
            statement.setFetchSize(Integer.MIN_VALUE);
            progress.update("TEMP_TABLE", "Creando tabla temporal y mappings", 0, 12);
            statement.execute(ResellReportSql.CREATE_TEMP);
            statement.executeUpdate(ResellReportSql.INSERT_TEMP);
            progress.update("QUERYING", "Ejecutando SELECT en streaming", 0, 20);
            try (ResultSet resultSet = statement.executeQuery(sql(type))) {
                long rows = writer.write(resultSet, target, textColumns(type), progress);
                return new ReportFile(UUID.randomUUID().toString(), type, target.getFileName().toString(), target,
                        rows, Files.size(target));
            }
        } catch (SQLException | IOException exception) {
            deleteIncomplete(target);
            throw new ReportGenerationException("No se pudo generar " + type.name().toLowerCase(), exception);
        } catch (RuntimeException exception) {
            deleteIncomplete(target);
            throw exception;
        }
    }

    Path reserveTarget(ReportType type) {
        LocalDateTime now = LocalDateTime.now(clock);
        String folder = type == ReportType.PRODUCTOS ? "producto" : "pedido";
        String prefix = type == ReportType.PRODUCTOS ? "ResellProductos_" : "ResellPedidos_";
        Path directory = workingDirectory.resolve("result/resell-informes").resolve(folder).toAbsolutePath().normalize();
        try {
            Files.createDirectories(directory);
            Path exact = directory.resolve(prefix + now.format(DATE) + ".xlsx");
            if (!Files.exists(exact)) return exact;
            Path timed = directory.resolve(prefix + now.format(DATE) + "_" + now.format(TIME) + ".xlsx");
            if (!Files.exists(timed)) return timed;
            int suffix = 2;
            while (Files.exists(directory.resolve(prefix + now.format(DATE) + "_" + now.format(TIME) + "_" + suffix + ".xlsx"))) suffix++;
            return directory.resolve(prefix + now.format(DATE) + "_" + now.format(TIME) + "_" + suffix + ".xlsx");
        } catch (IOException exception) {
            throw new ReportGenerationException("No se pudo preparar la ruta de salida", exception);
        }
    }

    private static String sql(ReportType type) { return type == ReportType.PRODUCTOS ? ResellReportSql.PRODUCTOS : ResellReportSql.PEDIDOS; }
    private static Set<String> textColumns(ReportType type) { return type == ReportType.PRODUCTOS ? PRODUCT_TEXT : ORDER_TEXT; }
    private static void deleteIncomplete(Path target) { try { Files.deleteIfExists(target); } catch (IOException ignored) { } }

    public static class ReportGenerationException extends RuntimeException {
        public ReportGenerationException(String message, Throwable cause) { super(message, cause); }
    }
}
