package com.inditex.sos.postsales.web;

import com.inditex.sos.postsales.application.PostSalesExecutionService;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cuadre-postventa/executions")
public class PostSalesController {
    private final PostSalesExecutionService service;

    public PostSalesController(PostSalesExecutionService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<PostSalesExecutionResponse> start() {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(PostSalesExecutionResponse.from(service.start()));
    }

    @GetMapping("/{executionId}")
    public PostSalesExecutionResponse status(@PathVariable UUID executionId) {
        return PostSalesExecutionResponse.from(service.find(executionId));
    }

    @PostMapping("/{executionId}/open-file")
    public Map<String, String> openFile(@PathVariable UUID executionId) {
        service.openFile(executionId);
        return Map.of("status", "opened");
    }

    @PostMapping("/{executionId}/open-folder")
    public Map<String, String> openFolder(@PathVariable UUID executionId) {
        service.openFolder(executionId);
        return Map.of("status", "opened");
    }

    @PostMapping("/open-folder")
    public Map<String, String> openResultsFolder() {
        service.openResultsFolder();
        return Map.of("status", "opened");
    }
}
