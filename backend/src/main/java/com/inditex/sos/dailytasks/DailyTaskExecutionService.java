package com.inditex.sos.dailytasks;

import jakarta.annotation.PreDestroy;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Service;

@Service
public class DailyTaskExecutionService {
    private final JiraDailyTaskClient jira;
    private final Map<UUID, DailyTaskExecution> executions = new ConcurrentHashMap<>();
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public DailyTaskExecutionService(JiraDailyTaskClient jira) { this.jira = jira; }

    public DailyTaskExecution start() {
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("Ya existe una creación de tareas diarias en ejecución");
        }
        DailyTaskExecution execution = new DailyTaskExecution();
        executions.put(execution.id(), execution);
        executor.submit(() -> execute(execution));
        return execution;
    }

    public DailyTaskExecution find(UUID id) {
        DailyTaskExecution execution = executions.get(id);
        if (execution == null) throw new IllegalArgumentException("Ejecución de tareas diarias no encontrada");
        return execution;
    }

    private void execute(DailyTaskExecution execution) {
        try {
            var templates = jira.templates();
            for (int index = 0; index < templates.size(); index++) {
                var template = templates.get(index);
                int basePercent = index * 100 / templates.size();
                execution.progress("CREATING", "Creando " + template.label(), index, basePercent);
                String issueKey = jira.create(template);
                execution.issueCreated(issueKey);
                execution.progress("LINKING", "Asignando actividad a " + issueKey, index,
                        basePercent + 100 / templates.size() / 2);
                jira.assignActivity(issueKey);
                execution.progress("CREATED", issueKey + " completado", index + 1,
                        (index + 1) * 100 / templates.size());
            }
            execution.completed();
        } catch (RuntimeException exception) {
            execution.failed(safeMessage(exception));
        } finally {
            running.set(false);
        }
    }

    private static String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? "No se pudieron crear las tareas diarias" : message;
    }

    @PreDestroy void close() { executor.shutdownNow(); }
}
