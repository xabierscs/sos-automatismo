package com.inditex.sos.reports.application;

import com.inditex.sos.reports.domain.ReportExecution;
import com.inditex.sos.reports.domain.ReportFile;
import com.inditex.sos.reports.domain.ReportType;
import jakarta.annotation.PreDestroy;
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
public class ReportExecutionService {
    private final ReportGenerator generator;
    private final Map<UUID, ReportExecution> executions = new ConcurrentHashMap<>();
    private final Map<ReportType, AtomicBoolean> running = Map.of(
            ReportType.PRODUCTOS, new AtomicBoolean(), ReportType.PEDIDOS, new AtomicBoolean());
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public ReportExecutionService(ReportGenerator generator) {
        this.generator = generator;
    }

    public synchronized ReportExecution start(ReportType requestedType) {
        List<ReportType> types = concreteTypes(requestedType);
        if (types.stream().anyMatch(type -> running.get(type).get())) {
            throw new ReportAlreadyRunningException("Ya existe una ejecución activa para uno de los informes solicitados");
        }
        types.forEach(type -> running.get(type).set(true));
        ReportExecution execution = new ReportExecution(requestedType);
        executions.put(execution.id(), execution);
        executor.submit(() -> execute(execution, types));
        return execution;
    }

    public ReportExecution find(UUID id) {
        ReportExecution execution = executions.get(id);
        if (execution == null) throw new ReportNotFoundException("Ejecución no encontrada");
        return execution;
    }

    public ReportFile findFile(UUID executionId, String fileId) {
        return find(executionId).files().stream().filter(file -> file.id().equals(fileId)).findFirst()
                .orElseThrow(() -> new ReportNotFoundException("Archivo no encontrado para esta ejecución"));
    }

    private void execute(ReportExecution execution, List<ReportType> types) {
        List<ReportFile> files = new ArrayList<>();
        try {
            execution.running("STARTING", "Preparando generación", 2);
            for (int index = 0; index < types.size(); index++) {
                ReportType type = types.get(index);
                int base = index * 100 / types.size();
                int span = 100 / types.size();
                files.add(generator.generate(type, (stage, message, rows, percent) -> {
                    Integer totalPercent = percent == null ? null : Math.min(99, base + percent * span / 100);
                    execution.progress(type.name() + "_" + stage, message, rows, totalPercent);
                }));
            }
            execution.completed(files);
        } catch (RuntimeException exception) {
            execution.failed(safeMessage(exception));
        } finally {
            types.forEach(type -> running.get(type).set(false));
        }
    }

    private static List<ReportType> concreteTypes(ReportType type) {
        return type == ReportType.AMBOS ? List.of(ReportType.PRODUCTOS, ReportType.PEDIDOS) : List.of(type);
    }

    private static String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? "No se pudo generar el informe" : message;
    }

    @PreDestroy
    void close() {
        executor.shutdownNow();
    }
}
