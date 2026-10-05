package com.inditex.sos.logs.web;

import com.inditex.sos.logs.application.OperationalLogArchiveService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/logs")
public class OperationalLogController {
    private final OperationalLogArchiveService service;

    public OperationalLogController(OperationalLogArchiveService service) { this.service = service; }

    @GetMapping
    public List<OperationalLogFileResponse> findAll() { return service.findAll(); }
}
