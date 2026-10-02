package com.inditex.sos.cuadretec.web;

import com.inditex.sos.cuadretec.application.CuadreTecExecution;
import com.inditex.sos.cuadretec.application.CuadreTecService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.time.Instant;
import com.inditex.sos.cuadretec.domain.CuadreTecSummary;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cuadre-tec")
public class CuadreTecController {
    private final CuadreTecService service;
    public CuadreTecController(CuadreTecService service) { this.service = service; }

    @PostMapping("/executions") public ResponseEntity<ExecutionResponse> start() { return ResponseEntity.status(HttpStatus.ACCEPTED).body(ExecutionResponse.from(service.start())); }
    @GetMapping("/executions/{id}") public ExecutionResponse status(@PathVariable UUID id) { return ExecutionResponse.from(service.find(id)); }
    @PostMapping("/open-file") public Map<String, String> openFile() { service.exportAndOpenWorkbook(); return opened(); }
    @PostMapping("/open-folder") public Map<String, String> openFolder() { service.openFolder(); return opened(); }

    @GetMapping("/rows")
    public CuadreTecService.RowsPage rows(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size,
            @RequestParam(defaultValue = "") String search, @RequestParam(defaultValue = "") String store,
            @RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "") String caseName,
            @RequestParam(defaultValue = "") String priority) {
        return service.rows(page, size, search, store, status, caseName, priority);
    }

    @PatchMapping("/comments") public CuadreTecService.UpdateResult comments(@Valid @RequestBody CommentRequest request) { return service.updateComments(request.changes()); }
    @PostMapping("/open-urls") public CuadreTecService.OpenUrlsResult openUrls(@Valid @RequestBody OpenUrlsRequest request) { return service.openUrls(request.recordIds()); }
    private static Map<String, String> opened() { return Map.of("status", "opened"); }

    public record CommentRequest(@NotEmpty @Size(max = 500) List<CuadreTecService.CommentChange> changes) { public CommentRequest { changes = changes == null ? List.of() : List.copyOf(changes); } }
    public record OpenUrlsRequest(@NotEmpty @Size(max = 25) List<Long> recordIds) { public OpenUrlsRequest { recordIds = recordIds == null ? List.of() : List.copyOf(recordIds); } }
    public record ExecutionResponse(UUID id, String status, String stage, String message, long rows,
            Integer percent, Instant createdAt, Instant startedAt, Instant finishedAt, CuadreTecSummary result) {
        static ExecutionResponse from(CuadreTecExecution execution) {
            return new ExecutionResponse(execution.id(), execution.status(), execution.stage(), execution.message(),
                    execution.rows(), execution.percent(), execution.createdAt(), execution.startedAt(),
                    execution.finishedAt(), execution.result());
        }
    }
}
