package com.inditex.sos.reports.web;

import com.inditex.sos.reports.application.ReportExecutionService;
import com.inditex.sos.reports.domain.ReportExecution;
import com.inditex.sos.reports.domain.ReportFile;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/resell-informes/executions")
public class ResellReportController {
    private static final MediaType XLSX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    private final ReportExecutionService service;

    public ResellReportController(ReportExecutionService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<ReportExecutionResponse> start(@Valid @RequestBody StartReportRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ReportExecutionResponse.from(service.start(request.type())));
    }

    @GetMapping("/{executionId}")
    public ReportExecutionResponse status(@PathVariable UUID executionId) {
        return ReportExecutionResponse.from(service.find(executionId));
    }

    @GetMapping("/{executionId}/files/{fileId}")
    public ResponseEntity<Resource> download(@PathVariable UUID executionId, @PathVariable String fileId) {
        ReportFile file = service.findFile(executionId, fileId);
        FileSystemResource resource = new FileSystemResource(file.path());
        return ResponseEntity.ok().contentType(XLSX).contentLength(file.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.name()).build().toString())
                .body(resource);
    }
}
