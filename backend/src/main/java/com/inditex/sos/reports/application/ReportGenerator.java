package com.inditex.sos.reports.application;

import com.inditex.sos.reports.domain.ReportFile;
import com.inditex.sos.reports.domain.ReportType;

public interface ReportGenerator {
    ReportFile generate(ReportType type, ProgressListener progress);

    @FunctionalInterface
    interface ProgressListener {
        void update(String stage, String message, long rows, Integer percent);
    }
}
