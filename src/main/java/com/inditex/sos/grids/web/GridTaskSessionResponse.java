package com.inditex.sos.grids.web;

import com.inditex.sos.grids.domain.GridMarket;
import com.inditex.sos.grids.domain.GridTaskSession;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record GridTaskSessionResponse(UUID id, GridTaskSession.Status status,
                                      GridTaskSession.Operation operation, List<GridMarket> markets,
                                      Instant createdAt, Instant startedAt, Instant finishedAt,
                                      String logDirectory, List<GridTaskSession.LogEntry> logs) {
    public static GridTaskSessionResponse from(GridTaskSession session) {
        return new GridTaskSessionResponse(session.id(), session.status(), session.operation(), session.markets(),
                session.createdAt(), session.startedAt(), session.finishedAt(),
                session.logDirectory() == null ? null : session.logDirectory().toString(), session.logs());
    }
}
