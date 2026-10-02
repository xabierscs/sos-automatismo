package com.inditex.sos.reports.infrastructure;

import com.inditex.sos.reports.application.ReportGenerator.ProgressListener;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.Set;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.xssf.streaming.SXSSFCell;
import org.apache.poi.xssf.streaming.SXSSFRow;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class XlsxReportWriter {
    static final int ROW_WINDOW = 500;
    private static final int EXCEL_MAX_DATA_ROWS = 1_048_575;

    public long write(ResultSet resultSet, Path target, Set<String> textColumns, ProgressListener progress) {
        try {
            ResultSetMetaData metadata = resultSet.getMetaData();
            int columns = metadata.getColumnCount();
            try (SXSSFWorkbook workbook = new SXSSFWorkbook(ROW_WINDOW)) {
                workbook.setCompressTempFiles(true);
                SXSSFSheet sheet = workbook.createSheet("Data");
                CellStyle textStyle = textStyle(workbook);
                CellStyle headerStyle = headerStyle(workbook);
                boolean[] forceText = new boolean[columns + 1];
                SXSSFRow header = sheet.createRow(0);
                for (int column = 1; column <= columns; column++) {
                    String label = metadata.getColumnLabel(column);
                    forceText[column] = textColumns.contains(label);
                    SXSSFCell cell = header.createCell(column - 1);
                    cell.setCellStyle(headerStyle);
                    cell.setCellValue(label);
                }
                long rows = writeRows(resultSet, sheet, columns, forceText, textStyle, progress);
                progress.update("SAVING", "Serializando XLSX", rows, 95);
                try (OutputStream output = Files.newOutputStream(target)) {
                    workbook.write(output);
                }
                workbook.dispose();
                return rows;
            }
        } catch (SQLException | IOException exception) {
            throw new ReportWriteException("No se pudo escribir el fichero XLSX", exception);
        }
    }

    private long writeRows(ResultSet rs, SXSSFSheet sheet, int columns, boolean[] forceText,
            CellStyle textStyle, ProgressListener progress) throws SQLException {
        int rowIndex = 1;
        while (rs.next() && rowIndex <= EXCEL_MAX_DATA_ROWS) {
            SXSSFRow row = sheet.createRow(rowIndex++);
            for (int column = 1; column <= columns; column++) {
                SXSSFCell cell = row.createCell(column - 1);
                String value = clean(rs.getObject(column));
                if (forceText[column]) cell.setCellStyle(textStyle);
                cell.setCellValue(value);
            }
            long rows = rowIndex - 1L;
            if (rows % 5_000 == 0) progress.update("EXPORTING", rows + " filas exportadas", rows, null);
        }
        return rowIndex - 1L;
    }

    static String clean(Object value) {
        return value == null ? "" : value.toString().replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ');
    }

    private static CellStyle textStyle(SXSSFWorkbook workbook) {
        DataFormat format = workbook.createDataFormat();
        CellStyle style = workbook.createCellStyle();
        style.setDataFormat(format.getFormat("@"));
        return style;
    }

    private static CellStyle headerStyle(SXSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        org.apache.poi.ss.usermodel.Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    public static class ReportWriteException extends RuntimeException {
        public ReportWriteException(String message, Throwable cause) { super(message, cause); }
    }
}
