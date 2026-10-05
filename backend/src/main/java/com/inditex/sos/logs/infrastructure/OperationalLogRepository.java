package com.inditex.sos.logs.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.logs.web.OperationalLogEntryResponse;
import com.inditex.sos.logs.web.OperationalLogFileResponse;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
public class OperationalLogRepository {
    private static final TypeReference<Map<String, List<String>>> IDENTIFIERS_TYPE = new TypeReference<>() { };
    private static final TypeReference<List<String>> SCOPES_TYPE = new TypeReference<>() { };
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final ObjectMapper mapper;
    private final Path legacyRoot;

    @Autowired
    public OperationalLogRepository(ObjectMapper mapper,
            @Value("${sos.logs.database-path:result/logs/logs}") String databasePath,
            @Value("${sos.logs.legacy-dir:logs}") String legacyDirectory) {
        this(dataSource(databasePath), mapper, legacyDirectory);
    }

    OperationalLogRepository(DataSource dataSource, ObjectMapper mapper, String legacyDirectory) {
        this.jdbc = new JdbcTemplate(dataSource);
        this.transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        this.mapper = mapper;
        this.legacyRoot = Path.of(legacyDirectory).toAbsolutePath().normalize();
    }

    private static DataSource dataSource(String databasePath) {
        Path path = Path.of(databasePath).toAbsolutePath().normalize();
        if (path.getParent() != null) {
            try { Files.createDirectories(path.getParent()); }
            catch (IOException exception) { throw new IllegalStateException("No se pudo crear el directorio H2 de logs", exception); }
        }
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.h2.Driver");
        dataSource.setUrl("jdbc:h2:file:" + path.toString().replace('\\', '/')
                + ";DB_CLOSE_ON_EXIT=FALSE;AUTO_SERVER=FALSE");
        dataSource.setUsername("sa");
        dataSource.setPassword("");
        return dataSource;
    }

    @PostConstruct
    public void initialize() {
        jdbc.execute("CREATE TABLE IF NOT EXISTS OP_LOG (LOG_ID VARCHAR(1000) PRIMARY KEY,TASK VARCHAR(255) NOT NULL,LOG_DATE VARCHAR(32) NOT NULL,SESSION_NAME VARCHAR(255) NOT NULL,FILE_NAME VARCHAR(255) NOT NULL,OPERATION VARCHAR(255) NOT NULL,SCOPES_JSON CLOB NOT NULL,CREATED_AT TIMESTAMP WITH TIME ZONE NOT NULL)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS OP_LOG_ENTRY (LOG_ID VARCHAR(1000) NOT NULL REFERENCES OP_LOG(LOG_ID) ON DELETE CASCADE,SEQUENCE_NO BIGINT NOT NULL,EVENT_AT TIMESTAMP WITH TIME ZONE NOT NULL,LEVEL VARCHAR(16) NOT NULL,MESSAGE CLOB NOT NULL,IDENTIFIERS_JSON CLOB NOT NULL,PRIMARY KEY(LOG_ID,SEQUENCE_NO))");
        jdbc.execute("CREATE TABLE IF NOT EXISTS OP_LOG_METADATA (META_KEY VARCHAR(255) PRIMARY KEY,META_VALUE VARCHAR(4000) NOT NULL)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS IDX_OP_LOG_CREATED ON OP_LOG(CREATED_AT DESC)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS IDX_OP_LOG_ENTRY_EVENT ON OP_LOG_ENTRY(EVENT_AT)");
        migrateLegacyFiles();
    }

    public void create(String id, String task, String date, String session, String fileName,
            String operation, List<String> scopes, Instant createdAt) {
        jdbc.update("MERGE INTO OP_LOG(LOG_ID,TASK,LOG_DATE,SESSION_NAME,FILE_NAME,OPERATION,SCOPES_JSON,CREATED_AT) KEY(LOG_ID) VALUES(?,?,?,?,?,?,?,?)",
                id, task, date, session, fileName, operation, json(scopes), createdAt);
    }

    public void append(String id, long sequence, Instant timestamp, String level, String message,
            Map<String, List<String>> identifiers, List<String> scopes) {
        transactions.executeWithoutResult(status -> {
            jdbc.update("INSERT INTO OP_LOG_ENTRY(LOG_ID,SEQUENCE_NO,EVENT_AT,LEVEL,MESSAGE,IDENTIFIERS_JSON) VALUES(?,?,?,?,?,?)",
                    id, sequence, timestamp, level, message, json(identifiers));
            if (scopes != null && !scopes.isEmpty()) mergeScopes(id, scopes);
        });
    }

    public List<OperationalLogFileResponse> findAll() {
        return jdbc.query("SELECT LOG_ID,TASK,LOG_DATE,SESSION_NAME,FILE_NAME,OPERATION,SCOPES_JSON FROM OP_LOG ORDER BY CREATED_AT DESC,LOG_ID DESC",
                (result, row) -> new OperationalLogFileResponse(result.getString("LOG_ID"), result.getString("TASK"),
                        result.getString("LOG_DATE"), result.getString("SESSION_NAME"), result.getString("FILE_NAME"),
                        result.getString("OPERATION"), read(result.getString("SCOPES_JSON"), SCOPES_TYPE),
                        entries(result.getString("LOG_ID"))));
    }

    private List<OperationalLogEntryResponse> entries(String id) {
        return jdbc.query("SELECT SEQUENCE_NO,EVENT_AT,LEVEL,MESSAGE,IDENTIFIERS_JSON FROM OP_LOG_ENTRY WHERE LOG_ID=? ORDER BY SEQUENCE_NO",
                (result, row) -> new OperationalLogEntryResponse(result.getLong("SEQUENCE_NO"),
                        result.getObject("EVENT_AT", java.time.OffsetDateTime.class).toInstant(), result.getString("LEVEL"),
                        result.getString("MESSAGE"), read(result.getString("IDENTIFIERS_JSON"), IDENTIFIERS_TYPE)), id);
    }

    private void mergeScopes(String id, List<String> additional) {
        String current = jdbc.queryForObject("SELECT SCOPES_JSON FROM OP_LOG WHERE LOG_ID=?", String.class, id);
        Set<String> merged = new LinkedHashSet<>(read(current, SCOPES_TYPE));
        if (merged.addAll(additional)) jdbc.update("UPDATE OP_LOG SET SCOPES_JSON=? WHERE LOG_ID=?", json(List.copyOf(merged)), id);
    }

    private void migrateLegacyFiles() {
        if (!Files.isDirectory(legacyRoot)) return;
        try (Stream<Path> paths = Files.walk(legacyRoot)) {
            List<Path> files = paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".jsonl")).sorted().toList();
            for (Path file : files) migrate(file);
            jdbc.update("MERGE INTO OP_LOG_METADATA(META_KEY,META_VALUE) KEY(META_KEY) VALUES(?,?)",
                    "legacy.last-scan", Instant.now().toString());
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudieron migrar los logs existentes a H2", exception);
        }
    }

    private void migrate(Path file) {
        String id = legacyRoot.relativize(file).toString().replace('\\', '/');
        Long exists = jdbc.queryForObject("SELECT COUNT(*) FROM OP_LOG WHERE LOG_ID=?", Long.class, id);
        if (exists != null && exists > 0) return;
        try {
            List<JsonNode> nodes = Files.readAllLines(file, StandardCharsets.UTF_8).stream()
                    .filter(line -> !line.isBlank()).map(this::node).toList();
            if (nodes.isEmpty()) return;
            Path relative = legacyRoot.relativize(file);
            JsonNode first = nodes.get(0);
            List<String> scopes = new ArrayList<>();
            nodes.forEach(value -> value.path("markets").forEach(scope -> {
                if (!scopes.contains(scope.asText())) scopes.add(scope.asText());
            }));
            transactions.executeWithoutResult(status -> {
                create(id, part(relative, 0, "general"), part(relative, 1, ""), part(relative, 2, ""),
                        file.getFileName().toString(), first.path("operation").asText(operationFromFile(file)), scopes,
                        Instant.parse(first.path("timestamp").asText()));
                for (int index = 0; index < nodes.size(); index++) {
                    JsonNode value = nodes.get(index);
                    jdbc.update("INSERT INTO OP_LOG_ENTRY(LOG_ID,SEQUENCE_NO,EVENT_AT,LEVEL,MESSAGE,IDENTIFIERS_JSON) VALUES(?,?,?,?,?,?)",
                            id, value.path("sequence").asLong(index + 1L), Instant.parse(value.path("timestamp").asText()),
                            value.path("level").asText("INFO"), value.path("message").asText(""),
                            json(readIdentifiers(value.path("identifiers"))));
                }
            });
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("No se pudo migrar " + file, exception);
        }
    }

    private JsonNode node(String line) {
        try { return mapper.readTree(line); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Linea JSONL no valida", exception); }
    }

    private static Map<String, List<String>> readIdentifiers(JsonNode node) {
        if (!node.isObject()) return Map.of();
        Map<String, List<String>> result = new java.util.LinkedHashMap<>();
        node.fields().forEachRemaining(field -> {
            List<String> values = new ArrayList<>();
            field.getValue().forEach(value -> values.add(value.asText()));
            result.put(field.getKey(), List.copyOf(values));
        });
        return Map.copyOf(result);
    }

    private String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("No se pudo serializar el log", exception); }
    }

    private <T> T read(String value, TypeReference<T> type) {
        try { return mapper.readValue(value, type); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Datos de log H2 no validos", exception); }
    }

    private static String part(Path path, int index, String fallback) {
        return path.getNameCount() > index ? path.getName(index).toString() : fallback;
    }

    private static String operationFromFile(Path path) {
        String file = path.getFileName().toString();
        int separator = file.lastIndexOf('-');
        int extension = file.lastIndexOf('.');
        return separator >= 0 && extension > separator ? file.substring(separator + 1, extension).toUpperCase() : "LOG";
    }
}
