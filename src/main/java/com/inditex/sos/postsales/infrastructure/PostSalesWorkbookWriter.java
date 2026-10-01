package com.inditex.sos.postsales.infrastructure;

import com.inditex.sos.postsales.domain.PostSalesRow;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class PostSalesWorkbookWriter {
    private static final String[] HEADERS = {"ORDER_ID", "GROUP_ORDER_ID (SQL)", "DATE_CREATED (SQL)",
            "ORDER_STATUS (SQL)", "STORE_CODE", "orderId (Mongo)", "groupOrderId (Mongo)",
            "placedAt (Mongo)", "externalStatus (Mongo)", "RESULTADO CUADRE", "CASO"};

    public void write(List<PostSalesRow> rows, Path target) throws IOException {
        try (SXSSFWorkbook workbook = new SXSSFWorkbook(500)) {
            workbook.setCompressTempFiles(true);
            CellStyle header = style(workbook, IndexedColors.DARK_BLUE, true);
            CellStyle ok = style(workbook, IndexedColors.LIGHT_GREEN, false);
            CellStyle review = style(workbook, IndexedColors.LIGHT_YELLOW, false);
            CellStyle onlySql = style(workbook, IndexedColors.ROSE, false);
            CellStyle onlyMongo = style(workbook, IndexedColors.LIGHT_CORNFLOWER_BLUE, false);
            Sheet sheet = workbook.createSheet("Cuadre");
            Row headerRow = sheet.createRow(0);
            for (int column = 0; column < HEADERS.length; column++) {
                headerRow.createCell(column).setCellValue(HEADERS[column]);
                headerRow.getCell(column).setCellStyle(header);
                sheet.setColumnWidth(column, Math.min(15000, Math.max(3000, HEADERS[column].length() * 320)));
            }
            for (int index = 0; index < rows.size(); index++) {
                PostSalesRow source = rows.get(index);
                String[] values = {source.orderId(), source.sqlGroupOrderId(), source.sqlCreatedAt(), source.sqlStatus(),
                        source.storeCode(), source.mongoOrderId(), source.mongoGroupOrderId(), source.mongoPlacedAt(),
                        source.mongoStatus(), source.result(), source.caseName()};
                CellStyle rowStyle = "SOLO EN SQL".equals(source.result()) ? onlySql
                        : "SOLO EN MONGO".equals(source.result()) ? onlyMongo
                        : "OK".equals(source.caseName()) ? ok : review;
                Row row = sheet.createRow(index + 1);
                for (int column = 0; column < values.length; column++) {
                    row.createCell(column).setCellValue(values[column]);
                    row.getCell(column).setCellStyle(rowStyle);
                }
            }
            sheet.createFreezePane(0, 1);
            sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(0, rows.size(), 0, HEADERS.length - 1));
            writeSummary(workbook, rows, header);
            try (OutputStream output = Files.newOutputStream(target)) { workbook.write(output); }
            workbook.dispose();
        }
    }

    private static void writeSummary(SXSSFWorkbook workbook, List<PostSalesRow> rows, CellStyle header) {
        long totalSql = rows.stream().filter(row -> !"SOLO EN MONGO".equals(row.result())).count();
        long totalMongo = rows.stream().filter(row -> !"SOLO EN SQL".equals(row.result())).count();
        long matched = rows.stream().filter(row -> "CUADRADO".equals(row.result())).count();
        long onlySql = rows.stream().filter(row -> "SOLO EN SQL".equals(row.result())).count();
        long onlyMongo = rows.stream().filter(row -> "SOLO EN MONGO".equals(row.result())).count();
        long ok = rows.stream().filter(row -> "OK".equals(row.caseName())).count();
        long review = rows.stream().filter(row -> "Revisar SIEMPRE".equals(row.caseName())).count();
        double percentage = totalSql == 0 ? 0 : 100.0 * matched / totalSql;
        String[][] values = {{"CONCEPTO", "VALOR"},
                {"Generado", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))},
                {"Total registros SQL", Long.toString(totalSql)}, {"Total registros MongoDB", Long.toString(totalMongo)},
                {"Cuadrados (en ambas fuentes)", Long.toString(matched)}, {"Solo en SQL", Long.toString(onlySql)},
                {"Solo en MongoDB", Long.toString(onlyMongo)},
                {"Porcentaje de cuadre (sobre SQL)", String.format("%.2f%%", percentage)},
                {"--- DESGLOSE POR CASO ---", ""}, {"CASO: OK", Long.toString(ok)},
                {"CASO: Revisar SIEMPRE", Long.toString(review)}, {"CASO: SOLO EN SQL", Long.toString(onlySql)},
                {"CASO: SOLO EN MONGO", Long.toString(onlyMongo)}};
        Sheet sheet = workbook.createSheet("Resumen");
        for (int index = 0; index < values.length; index++) {
            Row row = sheet.createRow(index);
            row.createCell(0).setCellValue(values[index][0]);
            row.createCell(1).setCellValue(values[index][1]);
            if (index == 0) {
                row.getCell(0).setCellStyle(header);
                row.getCell(1).setCellStyle(header);
            }
        }
        sheet.setColumnWidth(0, 11000);
        sheet.setColumnWidth(1, 5000);
    }

    private static CellStyle style(SXSSFWorkbook workbook, IndexedColors color, boolean bold) {
        CellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(color.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        if (bold) {
            var font = workbook.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            style.setFont(font);
        }
        return style;
    }
}
