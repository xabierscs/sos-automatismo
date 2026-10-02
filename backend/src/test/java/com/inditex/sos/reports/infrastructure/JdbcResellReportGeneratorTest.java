package com.inditex.sos.reports.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.inditex.sos.reports.domain.ReportType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JdbcResellReportGeneratorTest {
    @TempDir Path tempDir;

    @Test
    void preservesExactDailyNameAndAddsSafeSuffixWhenItExists() throws Exception {
        Clock clock = Clock.fixed(Instant.parse("2026-09-30T12:34:56Z"), ZoneOffset.UTC);
        JdbcResellReportGenerator generator = new JdbcResellReportGenerator(mock(AuroraConnectionFactory.class),
                mock(XlsxReportWriter.class), clock, tempDir);
        Path first = generator.reserveTarget(ReportType.PRODUCTOS);
        assertThat(first.toString().replace('\\', '/')).endsWith("result/resell-informes/producto/ResellProductos_20260930.xlsx");
        Files.createFile(first);
        Path second = generator.reserveTarget(ReportType.PRODUCTOS);
        assertThat(second.toString().replace('\\', '/')).endsWith("result/resell-informes/producto/ResellProductos_20260930_123456.xlsx");
    }
}
