package com.inditex.sos.dailytasks;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tareas-diarias/executions")
public class DailyTaskController {
    private final DailyTaskExecutionService service;

    public DailyTaskController(DailyTaskExecutionService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<DailyTaskExecutionResponse> start() {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(DailyTaskExecutionResponse.from(service.start()));
    }

    @GetMapping("/{executionId}")
    public DailyTaskExecutionResponse status(@PathVariable UUID executionId) {
        return DailyTaskExecutionResponse.from(service.find(executionId));
    }
}
