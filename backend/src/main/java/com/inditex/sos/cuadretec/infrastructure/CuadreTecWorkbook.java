package com.inditex.sos.cuadretec.infrastructure;

import com.inditex.sos.cuadretec.domain.CuadreTecEvent;
import com.inditex.sos.cuadretec.domain.CuadreTecRow;
import com.inditex.sos.cuadretec.domain.CuadreTecStoredRow;
import com.inditex.sos.cuadretec.domain.CuadreTecSummary;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class CuadreTecWorkbook {
    private static final String[] HEADERS={"RECORD_ID","ORDER_ID","COMENTARIO","ORDER_STATUS","CASO","PRIORIDAD","ES_DESCUADRADO","TRACKING","STORE_NAME","PLACED_AT","WINDOW_END","GROUP_ORDER_ID","TRACKING_NUMBER","IN_DROP_OFF","COLLECTED","IN_DROP_POINT","DELIVERED","CANCEL_TYPE","URL","COD_RECOGIDA"};

    public void write(CuadreTecRepository.Snapshot snapshot, Path target) {
        Path temp=target.resolveSibling(target.getFileName()+".tmp");
        try {
            Files.createDirectories(target.getParent());
            try(SXSSFWorkbook book=new SXSSFWorkbook(500)) {
                book.setCompressTempFiles(true); writeRows(book,"PEDIDOS",snapshot.active());
                writeEvents(book,snapshot.events()); writeSummary(book,summary(snapshot.active())); writeMetadata(book,snapshot.metadata(),snapshot.active().size());
                try(OutputStream out=Files.newOutputStream(temp)){book.write(out);} book.dispose();
            }
            validate(temp); replace(temp,target);
        } catch(IOException exception) {
            try{Files.deleteIfExists(temp);}catch(IOException ignored){}
            if (exception instanceof java.nio.file.AccessDeniedException)
                throw new IllegalStateException("Cierre el Excel de Cuadre TEC antes de generarlo de nuevo", exception);
            throw new IllegalStateException("No se pudo guardar el XLSX de Cuadre TEC",exception);
        }
    }

    public List<CuadreTecRow> read(Path target) {
        if(!Files.exists(target)) return List.of();
        try(InputStream input=Files.newInputStream(target);XSSFWorkbook book=new XSSFWorkbook(input)) {
            Sheet sheet=book.getSheet("PEDIDOS"); if(sheet==null) sheet=book.getSheet("Cuadre TEC"); if(sheet==null||sheet.getPhysicalNumberOfRows()<2)return List.of();
            Map<String,Integer> columns=columns(sheet.getRow(0)); DataFormatter f=new DataFormatter(); List<CuadreTecRow> result=new ArrayList<>();
            for(int i=1;i<=sheet.getLastRowNum();i++){Row row=sheet.getRow(i);if(row==null||value(row,columns,"ORDER_ID",f).isBlank())continue;String caso=value(row,columns,"CASO",f);int priority=columns.containsKey("PRIORIDAD")?number(row,columns,"PRIORIDAD",f):priority(caso);boolean mismatch=columns.containsKey("ES_DESCUADRADO")?number(row,columns,"ES_DESCUADRADO",f)==1:!caso.startsWith("OK");
                result.add(new CuadreTecRow(value(row,columns,"ORDER_ID",f),value(row,columns,f,"COMENTARIO","NOTAS"),value(row,columns,f,"ORDER_STATUS","STATUS"),caso,priority,mismatch,value(row,columns,"TRACKING",f),value(row,columns,f,"STORE_NAME","STORE"),value(row,columns,"PLACED_AT",f),value(row,columns,"WINDOW_END",f),value(row,columns,"GROUP_ORDER_ID",f),value(row,columns,"TRACKING_NUMBER",f),value(row,columns,"IN_DROP_OFF",f),value(row,columns,"COLLECTED",f),value(row,columns,"IN_DROP_POINT",f),value(row,columns,"DELIVERED",f),value(row,columns,f,"CANCEL_TYPE","CANCEL_T"),value(row,columns,"URL",f),value(row,columns,"COD_RECOGIDA",f),number(row,columns,"VALIDITY_ACCEPTED",f),number(row,columns,"VALIDITY_IN_TRANSIT",f),number(row,columns,"VALIDITY_CANCELLED",f),number(row,columns,"VALIDITY_IN_RE_IND_VALID",f),number(row,columns,"VALIDITY_SHIPPED",f),number(row,columns,"VALIDITY_CREATED",f),number(row,columns,"VALIDITY_NOT_RECEIVED",f),number(row,columns,"VALIDITY_DELIVERED",f),number(row,columns,"VALIDITY_LOST",f),number(row,columns,"VALIDITY_NO_TEC",f),Map.of()));}
            return List.copyOf(result);
        }catch(IOException exception){throw new IllegalStateException("No se pudo cargar el XLSX de Cuadre TEC",exception);}
    }

    private static void writeRows(SXSSFWorkbook book,String name,List<CuadreTecStoredRow> rows){Sheet sheet=book.createSheet(name);CellStyle header=style(book,IndexedColors.DARK_BLUE,true),ok=style(book,IndexedColors.LIGHT_GREEN,false),review=style(book,IndexedColors.LIGHT_YELLOW,false),error=style(book,IndexedColors.ROSE,false);Row heading=sheet.createRow(0);for(int i=0;i<HEADERS.length;i++){heading.createCell(i).setCellValue(HEADERS[i]);heading.getCell(i).setCellStyle(header);}for(int i=0;i<rows.size();i++){CuadreTecStoredRow stored=rows.get(i);CuadreTecRow source=stored.row();String[] values=values(stored);Row row=sheet.createRow(i+1);String caso=source.caso().trim().toUpperCase(java.util.Locale.ROOT);CellStyle rowStyle=caso.startsWith("OK")?ok:caso.startsWith("ERROR")||caso.startsWith("KO")?error:caso.isBlank()?null:review;for(int c=0;c<values.length;c++){Cell cell=row.createCell(c);cell.setCellValue(values[c]);if(rowStyle!=null)cell.setCellStyle(rowStyle);}}sheet.createFreezePane(0,1);sheet.setAutoFilter(new CellRangeAddress(0,Math.max(1,rows.size()),0,HEADERS.length-1));for(int i=0;i<HEADERS.length;i++)sheet.setColumnWidth(i,i==2?15000:Math.min(10000,Math.max(3000,HEADERS[i].length()*300)));}
    private static String[] values(CuadreTecStoredRow stored){CuadreTecRow r=stored.row();return new String[]{Long.toString(stored.recordId()),r.orderId(),r.comentario(),r.orderStatus(),r.caso(),Integer.toString(r.priority()),r.mismatched()?"1":"0",r.tracking(),r.storeName(),r.placedAt(),r.windowEnd(),r.groupOrderId(),r.trackingNumber(),r.inDropOff(),r.collected(),r.inDropPoint(),r.delivered(),r.cancelType(),r.url(),r.codRecogida()};}
    private static void writeEvents(SXSSFWorkbook book,List<CuadreTecEvent> events){Sheet sheet=book.createSheet("HISTORICO");String[] headers={"EVENT_ID","RECORD_ID","TIPO","CASO_ANTERIOR","CASO_NUEVO","COMENTARIO_ANTERIOR","COMENTARIO_NUEVO","FECHA"};Row h=sheet.createRow(0);for(int i=0;i<headers.length;i++)h.createCell(i).setCellValue(headers[i]);int row=1;for(CuadreTecEvent e:events){Row r=sheet.createRow(row++);Object[] values={e.eventId(),e.recordId(),e.eventType(),e.oldCase(),e.newCase(),e.oldComment(),e.newComment(),e.occurredAt()};for(int i=0;i<values.length;i++)r.createCell(i).setCellValue(values[i]==null?"":values[i].toString());}}
    private static void writeSummary(SXSSFWorkbook book,CuadreTecSummary summary){Sheet sheet=book.createSheet("RESUMEN");String[][] basics={{"CONCEPTO","VALOR"},{"TOTAL",Long.toString(summary.total())},{"OK",Long.toString(summary.ok())},{"DESCUADRADOS",Long.toString(summary.mismatched())}};int row=0;for(String[] values:basics){Row r=sheet.createRow(row++);r.createCell(0).setCellValue(values[0]);r.createCell(1).setCellValue(values[1]);}for(var entry:summary.cases().entrySet()){Row r=sheet.createRow(row++);r.createCell(0).setCellValue(entry.getKey());r.createCell(1).setCellValue(entry.getValue());}}
    private static void writeMetadata(SXSSFWorkbook book,Map<String,String> metadata,int count){Sheet sheet=book.createSheet("METADATA");int row=0;Row generated=sheet.createRow(row++);generated.createCell(0).setCellValue("GENERADO");generated.createCell(1).setCellValue(LocalDateTime.now().toString());Row total=sheet.createRow(row++);total.createCell(0).setCellValue("FILAS");total.createCell(1).setCellValue(count);for(var entry:metadata.entrySet()){Row r=sheet.createRow(row++);r.createCell(0).setCellValue(entry.getKey());r.createCell(1).setCellValue(entry.getValue());}}
    private static CuadreTecSummary summary(List<CuadreTecStoredRow> rows){long mismatch=rows.stream().filter(r->r.row().mismatched()).count();Map<String,Long> cases=new java.util.LinkedHashMap<>();rows.stream().filter(r->r.row().mismatched()).forEach(r->cases.merge(r.row().caso(),1L,Long::sum));return new CuadreTecSummary(rows.size(),rows.size()-mismatch,mismatch,cases);}
    private static void validate(Path temp)throws IOException{try(InputStream in=Files.newInputStream(temp);XSSFWorkbook ignored=new XSSFWorkbook(in)){} }
    private static void replace(Path temp,Path target)throws IOException{try{Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);}}
    private static Map<String,Integer> columns(Row header){Map<String,Integer> result=new HashMap<>();for(Cell cell:header)result.put(cell.getStringCellValue().trim().toUpperCase(java.util.Locale.ROOT),cell.getColumnIndex());return result;}
    private static String value(Row row,Map<String,Integer> columns,String name,DataFormatter f){Integer index=columns.get(name);return index==null?"":f.formatCellValue(row.getCell(index));}
    private static String value(Row row,Map<String,Integer> columns,DataFormatter f,String...names){for(String name:names)if(columns.containsKey(name))return value(row,columns,name,f);return "";}
    private static int number(Row row,Map<String,Integer> columns,String name,DataFormatter f){try{String value=value(row,columns,name,f);return value.isBlank()?0:(int)Double.parseDouble(value);}catch(NumberFormatException ignored){return 0;}}
    private static int priority(String caso){String value=caso==null?"":caso.trim().toUpperCase(java.util.Locale.ROOT);if(value.startsWith("OK"))return 99;if(value.startsWith("ERROR")||value.startsWith("KO"))return 1;return value.isBlank()?50:3;}
    private static CellStyle style(SXSSFWorkbook book,IndexedColors color,boolean bold){CellStyle style=book.createCellStyle();style.setFillForegroundColor(color.getIndex());style.setFillPattern(FillPatternType.SOLID_FOREGROUND);if(bold){var font=book.createFont();font.setBold(true);font.setColor(IndexedColors.WHITE.getIndex());style.setFont(font);}return style;}
}
