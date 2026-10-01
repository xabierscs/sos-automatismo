package com.inditex.sos.cuadretec.domain;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class CuadreTecClassifier {
    private static final Set<String> EMPTY = Set.of("", "none", "null", "nat", "nan");
    private static final Map<String, Integer> PRIORITIES = Map.ofEntries(
            Map.entry("CANCELLED AUTO - PAQUETE EN PLAZO", 1),
            Map.entry("CREATED - CON TRACKING", 1),
            Map.entry("IN_DROP_POINT - CON DELIVERED EN TEC", 1),
            Map.entry("IN_TRANSIT - CON DELIVERED EN TEC", 1),
            Map.entry("IN_TRANSIT - CON IN_DROP_POINT EN TEC", 1),
            Map.entry("LOST - CON ENTREGA EN TEC", 1),
            Map.entry("DELIVERED - SIN FECHA EN TEC", 2),
            Map.entry("SHIPPED - SIN TRACKING", 2),
            Map.entry("IN_TRANSIT - SIN TRACKING", 2),
            Map.entry("IN_TRANSIT - SIN COLLECTED EN TEC", 2),
            Map.entry("IN_DROP_POINT - SIN FECHA EN TEC", 2),
            Map.entry("ACCEPTED - CON TRACKING SIN DELIVERED EN TEC", 2),
            Map.entry("ACCEPTED - SIN TRACKING", 3),
            Map.entry("SIN DATOS EN TEC", 3),
            Map.entry("RECEIVED - REVISIÓN MANUAL", 4),
            Map.entry("DESCUADRADO - REVISAR", 4));

    public CuadreTecClassification classify(CuadreTecRow row) {
        String structural = detectStructuralMismatch(row);
        boolean isOk = maxValidity(row) > 0;
        boolean mismatched = !isOk || structural != null;
        String caseName = classifyCase(row, structural, isOk);
        int priority = PRIORITIES.getOrDefault(caseName, caseName.startsWith("OK") ? 99 : 50);
        return new CuadreTecClassification(caseName, priority, mismatched);
    }

    String detectStructuralMismatch(CuadreTecRow row) {
        String status = normalized(row.orderStatus());
        if ("IN_DROP_POINT".equals(status) && has(row.delivered()))
            return "IN_DROP_POINT - CON DELIVERED EN TEC";
        if ("IN_DROP_POINT".equals(status) && !has(row.inDropPoint()))
            return "IN_DROP_POINT - SIN FECHA EN TEC";
        if ("IN_TRANSIT".equals(status) && has(row.delivered()))
            return "IN_TRANSIT - CON DELIVERED EN TEC";
        if ("IN_TRANSIT".equals(status) && has(row.inDropPoint()) && !has(row.delivered()))
            return "IN_TRANSIT - CON IN_DROP_POINT EN TEC";
        if ("IN_TRANSIT".equals(status) && "SIN TRACKING".equals(normalized(row.tracking())))
            return "IN_TRANSIT - SIN TRACKING";
        if ("IN_TRANSIT".equals(status) && !has(row.collected()))
            return "IN_TRANSIT - SIN COLLECTED EN TEC";
        if ("DELIVERED".equals(status) && !has(row.delivered()))
            return "DELIVERED - SIN FECHA EN TEC";
        if ("SHIPPED".equals(status) && "SIN TRACKING".equals(normalized(row.tracking())))
            return "SHIPPED - SIN TRACKING";
        if ("LOST".equals(status) && has(row.delivered()))
            return "LOST - CON ENTREGA EN TEC";
        if ("CREATED".equals(status) && "CON TRACKING".equals(normalized(row.tracking())))
            return "CREATED - CON TRACKING";
        if ("ACCEPTED".equals(status) && "SIN TRACKING".equals(normalized(row.tracking())))
            return "ACCEPTED - SIN TRACKING";
        if ("ACCEPTED".equals(status) && "CON TRACKING".equals(normalized(row.tracking())) && !has(row.delivered()))
            return "ACCEPTED - CON TRACKING SIN DELIVERED EN TEC";
        if (Set.of("CANCELLED", "REJECTED", "IN_DISPUTE", "INCIDENCE").contains(status)
                && "AUTO".equals(normalized(row.cancelType()))
                && "CON TRACKING".equals(normalized(row.tracking())) && depositedInTime(row))
            return "CANCELLED AUTO - PAQUETE EN PLAZO";
        return null;
    }

    private static String classifyCase(CuadreTecRow row, String structural, boolean isOk) {
        if (row.validityNotReceived() == 0 || "RECEIVED".equals(normalized(row.orderStatus())))
            return "RECEIVED - REVISIÓN MANUAL";
        if (structural != null) return structural;
        if (isOk) {
            if (row.validityDelivered() == 1) return "OK - DELIVERED";
            if (row.validityCancelled() == 1) return "OK - CANCELLED";
            if (row.validityInTransit() == 1) return "OK - IN_TRANSIT";
            if (row.validityShipped() == 1) return "OK - SHIPPED";
            if (row.validityAccepted() == 1) return "OK - ACCEPTED";
            if (row.validityCreated() == 1) return "OK - CREATED";
            if (row.validityLost() == 1) return "OK - LOST";
            if (row.validityInReIndValid() == 1) return "OK - INCIDENCE/REJECTED/IN_DISPUTE";
            if (row.validityNoTec() == 1) return "OK - SIN TEC";
            return "OK";
        }
        if (!has(row.codRecogida()) && !has(row.url()) && !has(row.inDropOff()) && !has(row.collected())
                && !has(row.delivered()) && !has(row.inDropPoint())) return "SIN DATOS EN TEC";
        return "DESCUADRADO - REVISAR";
    }

    private static boolean depositedInTime(CuadreTecRow row) {
        List<LocalDateTime> candidates = new ArrayList<>();
        LocalDateTime inDropOff = parseLocal(row.inDropOff());
        LocalDateTime collected = parseLocal(row.collected());
        if (inDropOff != null) candidates.add(inDropOff);
        if (collected != null) candidates.add(collected);
        LocalDateTime deposit = candidates.stream().min(LocalDateTime::compareTo).orElse(null);
        LocalDateTime end = parseLocal(row.windowEnd());
        return deposit != null && end != null && !deposit.isAfter(end.minusHours(21));
    }

    private static int maxValidity(CuadreTecRow row) {
        return java.util.stream.IntStream.of(row.validityAccepted(), row.validityInTransit(), row.validityCancelled(),
                row.validityInReIndValid(), row.validityShipped(), row.validityCreated(), row.validityNotReceived(),
                row.validityDelivered(), row.validityLost(), row.validityNoTec()).max().orElse(0);
    }

    static boolean has(String value) {
        return value != null && !EMPTY.contains(value.trim().toLowerCase(Locale.ROOT));
    }

    static LocalDateTime parseLocal(String value) {
        if (!has(value)) return null;
        String text = value.trim();
        try { return OffsetDateTime.parse(text).toLocalDateTime(); }
        catch (DateTimeParseException ignored) { }
        try { return Instant.parse(text).atOffset(ZoneOffset.UTC).toLocalDateTime(); }
        catch (DateTimeParseException ignored) { }
        try { return LocalDateTime.parse(text); }
        catch (DateTimeParseException ignored) { return null; }
    }

    private static String normalized(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT).replace('_', ' ')
                .replace("IN DROP POINT", "IN_DROP_POINT").replace("IN DROP OFF", "IN_DROP_OFF")
                .replace("IN TRANSIT", "IN_TRANSIT").replace("NOT RECEIVED", "NOT_RECEIVED")
                .replace("IN RE IND VALID", "IN_RE_IND_VALID");
    }

}
