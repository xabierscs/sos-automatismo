package com.inditex.sos.reports.application;

public class ReportAlreadyRunningException extends RuntimeException {
    public ReportAlreadyRunningException(String message) {
        super(message);
    }
}
