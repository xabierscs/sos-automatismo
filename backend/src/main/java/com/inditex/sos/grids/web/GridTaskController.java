package com.inditex.sos.grids.web;

import com.inditex.sos.grids.application.GridTaskService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/descuadre-grids/sessions")
public class GridTaskController {
    private final GridTaskService service;

    public GridTaskController(GridTaskService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<GridTaskSessionResponse> create() {
        return ResponseEntity.status(HttpStatus.CREATED).body(GridTaskSessionResponse.from(service.createSession()));
    }

    @GetMapping("/{id}")
    public GridTaskSessionResponse find(@PathVariable UUID id) {
        return GridTaskSessionResponse.from(service.find(id));
    }

    @GetMapping("/counts")
    public GridCountsResponse counts() {
        return service.counts();
    }

    @GetMapping("/counts/active-not-indexed")
    public long activeNotIndexedCount() {
        return service.activeNotIndexedCount();
    }

    @GetMapping("/counts/inactive-indexed")
    public long inactiveIndexedCount() {
        return service.inactiveIndexedCount();
    }

    @GetMapping("/counts/groups-without-active-products")
    public long groupsWithoutActiveProductsCount() {
        return service.groupsWithoutActiveProductsCount();
    }

    @PostMapping("/{id}/operations")
    public ResponseEntity<GridTaskSessionResponse> start(@PathVariable UUID id,
            @Valid @RequestBody StartGridOperationRequest request) {
        return ResponseEntity.accepted().body(GridTaskSessionResponse.from(
                service.start(id, request.operation(), request.safeMarkets())));
    }
}
