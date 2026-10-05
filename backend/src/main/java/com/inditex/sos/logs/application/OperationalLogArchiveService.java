package com.inditex.sos.logs.application;

import com.inditex.sos.logs.infrastructure.OperationalLogRepository;
import com.inditex.sos.logs.web.OperationalLogFileResponse;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class OperationalLogArchiveService {
    private final OperationalLogRepository repository;

    public OperationalLogArchiveService(OperationalLogRepository repository) { this.repository = repository; }

    public List<OperationalLogFileResponse> findAll() {
        return repository.findAll();
    }
}
