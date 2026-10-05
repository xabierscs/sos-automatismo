package com.inditex.sos.logs.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;

class OperationalLogRepositoryTest {
    @TempDir java.nio.file.Path temp;

    @Test
    void storesExecutionsEntriesAndMergedScopes() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:logs-" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        OperationalLogRepository repository = new OperationalLogRepository(dataSource, new ObjectMapper(), temp.toString());
        repository.initialize();

        Instant createdAt = Instant.parse("2026-10-01T08:43:42Z");
        repository.create("revivir-pedido/20261001/session/log.jsonl", "revivir-pedido", "20261001",
                "session", "log.jsonl", "REVIVE", List.of(), createdAt);
        repository.append("revivir-pedido/20261001/session/log.jsonl", 1, createdAt, "INFO", "Inicio",
                Map.of("ORDER_ID", List.of("1100000001")), List.of("EK"));

        var stored = repository.findAll().stream()
                .filter(log -> log.id().equals("revivir-pedido/20261001/session/log.jsonl")).findFirst().orElseThrow();
        assertThat(stored.scopes()).containsExactly("EK");
        assertThat(stored.logs()).hasSize(1);
        assertThat(stored.logs().get(0).identifiers()).containsEntry("ORDER_ID", List.of("1100000001"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM OP_LOG_ENTRY WHERE LOG_ID=?", Long.class,
                "revivir-pedido/20261001/session/log.jsonl")).isEqualTo(1L);
    }
}
