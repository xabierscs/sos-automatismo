package com.inditex.sos.logs.web;

import java.util.List;

public record OperationalLogFileResponse(String id, String task, String date, String session,
                                         String fileName, String operation, List<String> scopes,
                                         List<OperationalLogEntryResponse> logs) { }
