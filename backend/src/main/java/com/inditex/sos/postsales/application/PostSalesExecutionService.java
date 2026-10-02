package com.inditex.sos.postsales.application;

import com.inditex.sos.postsales.domain.PostSalesExecution;
import com.inditex.sos.postsales.domain.PostSalesResult;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Service;

@Service
public class PostSalesExecutionService {
    private static final Path RESULTS_DIRECTORY = Path.of("result/cuadre-postventa").toAbsolutePath().normalize();
    private final PostSalesReconciliationRunner runner;
    private final Map<UUID, PostSalesExecution> executions = new ConcurrentHashMap<>();
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public PostSalesExecutionService(PostSalesReconciliationRunner runner) { this.runner = runner; }

    public PostSalesExecution start() {
        if (!running.compareAndSet(false, true)) throw new IllegalStateException("Ya existe un Cuadre Postventa en ejecución");
        PostSalesExecution execution = new PostSalesExecution();
        executions.put(execution.id(), execution);
        executor.submit(() -> execute(execution));
        return execution;
    }

    public PostSalesExecution find(UUID id) {
        PostSalesExecution execution = executions.get(id);
        if (execution == null) throw new IllegalArgumentException("Ejecución de Cuadre Postventa no encontrada");
        return execution;
    }

    public void openFile(UUID id) { open(requireResult(id).path()); }

    public void openFolder(UUID id) {
        Path folder = requireResult(id).path().getParent();
        if (folder == null) throw new IllegalStateException("No se pudo resolver la carpeta del resultado");
        open(folder);
    }

    public void openResultsFolder() {
        try { Files.createDirectories(RESULTS_DIRECTORY); }
        catch (IOException exception) { throw new IllegalStateException("No se pudo crear la carpeta de resultados", exception); }
        open(RESULTS_DIRECTORY);
    }

    private void execute(PostSalesExecution execution) {
        try { execution.completed(runner.run(execution::progress)); }
        catch (RuntimeException exception) { execution.failed(safeMessage(exception)); }
        finally { running.set(false); }
    }

    private PostSalesResult requireResult(UUID id) {
        PostSalesResult result = find(id).result();
        if (result == null || !Files.exists(result.path())) throw new IllegalStateException("El archivo del cuadre no está disponible");
        return result;
    }

    private static void open(Path path) {
        try {
            new ProcessBuilder("explorer.exe", path.toString()).start();
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo abrir " + path.getFileName(), exception);
        }
    }

    private static String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? "No se pudo generar el Cuadre Postventa" : message;
    }

    @PreDestroy void close() { executor.shutdownNow(); }
}
