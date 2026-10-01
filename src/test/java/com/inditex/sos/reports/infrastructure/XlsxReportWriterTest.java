package com.inditex.sos.reports.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.util.Set;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class XlsxReportWriterTest {
    @TempDir Path tempDir;

    @Test
    void writesDataSheetBoldHeaderTextFormatAndCleansNewlines() throws Exception {
        ResultSet resultSet = mock(ResultSet.class);
        ResultSetMetaData metadata = mock(ResultSetMetaData.class);
        when(resultSet.getMetaData()).thenReturn(metadata);
        when(metadata.getColumnCount()).thenReturn(2);
        when(metadata.getColumnLabel(1)).thenReturn("SKU");
        when(metadata.getColumnLabel(2)).thenReturn("DESCRIPTION");
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getObject(1)).thenReturn("00123");
        when(resultSet.getObject(2)).thenReturn("line one\r\nline two");
        Path target = tempDir.resolve("report.xlsx");

        long rows = new XlsxReportWriter().write(resultSet, target, Set.of("SKU"), (a, b, c, d) -> { });

        assertThat(rows).isEqualTo(1);
        try (XSSFWorkbook workbook = new XSSFWorkbook(Files.newInputStream(target))) {
            assertThat(workbook.getSheetName(0)).isEqualTo("Data");
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(0).getCellStyle().getFont().getBold()).isTrue();
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(0).getCellType()).isEqualTo(CellType.STRING);
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(0).getCellStyle().getDataFormatString()).isEqualTo("@");
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(1).getStringCellValue()).isEqualTo("line one line two");
        }
    }
}
