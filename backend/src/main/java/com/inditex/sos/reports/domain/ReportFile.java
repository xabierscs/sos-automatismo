package com.inditex.sos.reports.domain;

import java.nio.file.Path;

public record ReportFile(String id, ReportType type, String name, Path path, long rows, long size) {
    public ReportFile {
        path = path.toAbsolutePath().normalize();
    }
}
