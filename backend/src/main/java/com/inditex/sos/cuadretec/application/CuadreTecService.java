package com.inditex.sos.cuadretec.application;

import com.inditex.sos.config.CuadreTecProperties;
import com.inditex.sos.cuadretec.domain.CuadreTecClassification;
import com.inditex.sos.cuadretec.domain.CuadreTecClassifier;
import com.inditex.sos.cuadretec.domain.CuadreTecRow;
import com.inditex.sos.cuadretec.domain.CuadreTecStoredRow;
import com.inditex.sos.cuadretec.domain.CuadreTecSummary;
import com.inditex.sos.cuadretec.infrastructure.CuadreTecRepository;
import com.inditex.sos.cuadretec.infrastructure.CuadreTecRepository.State;
import com.inditex.sos.cuadretec.infrastructure.CuadreTecWorkbook;
import com.inditex.sos.cuadretec.infrastructure.DataGravityClient;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Service;

@Service
public class CuadreTecService {
    private final DataGravityClient client;
    private final CuadreTecClassifier classifier;
    private final CuadreTecWorkbook workbook;
    private final CuadreTecRepository repository;
    private final Path excelDirectory;
    private final Map<UUID, CuadreTecExecution> executions = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicBoolean running = new AtomicBoolean();

    public CuadreTecService(DataGravityClient client, CuadreTecClassifier classifier, CuadreTecWorkbook workbook,
            CuadreTecRepository repository, CuadreTecProperties properties) {
        this.client = client; this.classifier = classifier; this.workbook = workbook; this.repository = repository;
        excelDirectory = Path.of(properties.getExcelDir()).toAbsolutePath().normalize();
    }

    public CuadreTecExecution start() {
        if (!running.compareAndSet(false, true)) throw new IllegalStateException("Ya existe un Cuadre TEC en ejecución");
        CuadreTecExecution execution = new CuadreTecExecution(); executions.put(execution.id(), execution);
        executor.submit(() -> execute(execution)); return execution;
    }
    public CuadreTecExecution find(UUID id) { CuadreTecExecution value = executions.get(id); if (value == null) throw new IllegalArgumentException("Ejecución de Cuadre TEC no encontrada"); return value; }

    public RowsPage rows(int page, int size, String search, String store, String status, String caseName,
            String priority) {
        if (page < 0 || size < 1 || size > 500) throw new IllegalArgumentException("Paginación no válida (size máximo 500)");
        CuadreTecRepository.Page result = repository.findPage(page, size, search, store, status, caseName, priority, State.ACTIVE);
        return new RowsPage(result.items().stream().map(RowResponse::from).toList(), result.total(), result.filteredTotal(),
                page, size, result.options(), result.summary());
    }

    public UpdateResult updateComments(List<CommentChange> changes) {
        if (changes == null || changes.isEmpty() || changes.size() > 500) throw new IllegalArgumentException("Debe enviar entre 1 y 500 comentarios");
        int updated = 0; List<String> errors = new ArrayList<>();
        for (CommentChange change : changes) {
            CuadreTecRepository.CommentResult result = repository.updateComment(change.recordId(), change.comment(), change.expectedVersion(), System.getProperty("user.name", "local"));
            if (result.updated()) updated++; else errors.add(change.recordId() + ": " + result.error());
        }
        return new UpdateResult(updated, errors);
    }

    public OpenUrlsResult openUrls(List<Long> recordIds) {
        if (recordIds == null || recordIds.isEmpty() || recordIds.size() > 25) throw new IllegalArgumentException("Seleccione entre 1 y 25 pedidos");
        int opened = 0; List<String> errors = new ArrayList<>();
        for (Long id : recordIds) {
            CuadreTecStoredRow stored = id == null ? null : repository.find(id);
            if (stored == null || !validUrl(stored.row().url())) { errors.add(id + ": URL no válida"); continue; }
            try { new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", stored.row().url()).start(); opened++; Thread.sleep(150); }
            catch (InterruptedException exception) { Thread.currentThread().interrupt(); errors.add(id + ": operación interrumpida"); break; }
            catch (IOException exception) { errors.add(id + ": no se pudo abrir"); }
        }
        return new OpenUrlsResult(opened, errors);
    }

    public void exportAndOpenWorkbook() {
        Path file = excelFile();
        workbook.write(repository.snapshot(), file);
        open(file);
    }
    public void openFolder() { try { Files.createDirectories(excelDirectory); } catch (IOException e) { throw new IllegalStateException("No se pudo crear la carpeta", e); } open(excelDirectory); }
    private Path excelFile() {
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        return excelDirectory.resolve("cuadre-tec-" + date + ".xlsx");
    }

    private void execute(CuadreTecExecution execution) {
        try {
            execution.progress("COUNTING", "Consultando total de DataGravity", 0, 0);
            List<CuadreTecRow> downloaded = client.download((rows, percent) -> execution.progress("DOWNLOADING", "Descargando páginas de DataGravity", rows, percent));
            List<CuadreTecRow> classified = downloaded.stream().map(row -> { CuadreTecClassification value = classifier.classify(row); return row.classified(value); }).toList();
            execution.progress("RECONCILING", "Actualizando workspace H2", classified.size(), 95);
            repository.reconcile(classified, false);
            execution.progress("COMPLETING", "Workspace H2 actualizado", classified.size(), 99);
            execution.completed(repository.findPage(0, 1, "", "", "", "", "", State.ACTIVE).summary());
        } catch (RuntimeException exception) { execution.failed(safe(exception)); } finally { running.set(false); }
    }
    private static boolean validUrl(String value) { try { URI uri=URI.create(value); return ("http".equalsIgnoreCase(uri.getScheme())||"https".equalsIgnoreCase(uri.getScheme()))&&uri.getHost()!=null; } catch (IllegalArgumentException e) { return false; } }
    private static void open(Path path) { try { new ProcessBuilder("explorer.exe", path.toString()).start(); } catch (IOException e) { throw new IllegalStateException("No se pudo abrir " + path.getFileName(), e); } }
    private static String safe(RuntimeException exception) { return exception.getMessage()==null||exception.getMessage().isBlank()?"No se pudo generar el Cuadre TEC":exception.getMessage(); }
    @PreDestroy void close() { executor.shutdownNow(); }

    public record CommentChange(long recordId, String comment, long expectedVersion) { }
    public record UpdateResult(int updated, List<String> errors) { public UpdateResult { errors=List.copyOf(errors); } }
    public record OpenUrlsResult(int opened, List<String> errors) { public OpenUrlsResult { errors=List.copyOf(errors); } }
    public record RowsPage(List<RowResponse> items, long total, long filteredTotal, int page, int size,
            CuadreTecRepository.FilterOptions options, CuadreTecSummary summary) { public RowsPage { items=List.copyOf(items); } }
    public record RowResponse(long recordId, long commentVersion, boolean active, Instant firstSeenAt, Instant lastSeenAt,
            Instant disappearedAt, String orderId, String comentario, String orderStatus, String caso, int priority,
            boolean mismatched, String tracking, String storeName, String placedAt, String windowEnd, String groupOrderId,
            String trackingNumber, String inDropOff, String collected, String inDropPoint, String delivered, String cancelType,
            String url, String codRecogida) {
        static RowResponse from(CuadreTecStoredRow stored) { CuadreTecRow r=stored.row(); return new RowResponse(stored.recordId(),stored.commentVersion(),stored.active(),stored.firstSeenAt(),stored.lastSeenAt(),stored.disappearedAt(),r.orderId(),r.comentario(),r.orderStatus(),r.caso(),r.priority(),r.mismatched(),r.tracking(),r.storeName(),r.placedAt(),r.windowEnd(),r.groupOrderId(),r.trackingNumber(),r.inDropOff(),r.collected(),r.inDropPoint(),r.delivered(),r.cancelType(),r.url(),r.codRecogida()); }
    }
}
