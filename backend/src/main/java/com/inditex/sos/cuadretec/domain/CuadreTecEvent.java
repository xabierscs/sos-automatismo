package com.inditex.sos.cuadretec.domain;

import java.time.Instant;

public record CuadreTecEvent(long eventId, long recordId, String eventType, String oldCase,
        String newCase, String oldComment, String newComment, Instant occurredAt) { }
