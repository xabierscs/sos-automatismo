package com.inditex.sos.logs.web;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record OperationalLogEntryResponse(long sequence, Instant timestamp, String level, String message,
                                          Map<String, List<String>> identifiers) { }
