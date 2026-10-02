package com.inditex.sos.cuadretec.domain;

import java.util.LinkedHashMap;
import java.util.Map;

public record CuadreTecRow(
        String orderId, String comentario, String orderStatus, String caso, int priority, boolean mismatched,
        String tracking, String storeName, String placedAt, String windowEnd, String groupOrderId,
        String trackingNumber, String inDropOff, String collected, String inDropPoint,
        String delivered, String cancelType, String url, String codRecogida,
        int validityAccepted, int validityInTransit, int validityCancelled,
        int validityInReIndValid, int validityShipped, int validityCreated,
        int validityNotReceived, int validityDelivered, int validityLost, int validityNoTec,
        Map<String, Object> extraFields) {

    public CuadreTecRow {
        orderId = safe(orderId);
        comentario = safe(comentario);
        orderStatus = safe(orderStatus);
        caso = safe(caso);
        tracking = safe(tracking);
        storeName = safe(storeName);
        placedAt = safe(placedAt);
        windowEnd = safe(windowEnd);
        groupOrderId = safe(groupOrderId);
        trackingNumber = safe(trackingNumber);
        inDropOff = safe(inDropOff);
        collected = safe(collected);
        inDropPoint = safe(inDropPoint);
        delivered = safe(delivered);
        cancelType = safe(cancelType);
        url = safe(url);
        codRecogida = safe(codRecogida);
        extraFields = Map.copyOf(extraFields == null ? Map.of() : new LinkedHashMap<>(extraFields));
    }

    public CuadreTecRow classified(CuadreTecClassification classification) {
        return copy(comentario, classification.caseName(), classification.priority(), classification.mismatched());
    }

    public CuadreTecRow withComment(String comment) { return copy(comment, caso, priority, mismatched); }

    private CuadreTecRow copy(String comment, String caseName, int priorityValue, boolean mismatchValue) {
        return new CuadreTecRow(orderId, comment, orderStatus, caseName, priorityValue, mismatchValue, tracking,
                storeName, placedAt, windowEnd, groupOrderId, trackingNumber, inDropOff, collected,
                inDropPoint, delivered, cancelType, url, codRecogida, validityAccepted,
                validityInTransit, validityCancelled, validityInReIndValid, validityShipped,
                validityCreated, validityNotReceived, validityDelivered, validityLost,
                validityNoTec, extraFields);
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
