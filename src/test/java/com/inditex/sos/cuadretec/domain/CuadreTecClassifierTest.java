package com.inditex.sos.cuadretec.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class CuadreTecClassifierTest {
    private final CuadreTecClassifier classifier = new CuadreTecClassifier();

    @Test void receivedHasManualPriority() {
        assertCase(row("RECEIVED", "SIN TRACKING", "", "", "", "", "", "", validity(1)),
                "RECEIVED - REVISIÓN MANUAL", 4, false);
    }

    @Test void structuralRulesKeepTheirRequiredOrder() {
        assertCase(row("IN_DROP_POINT", "CON TRACKING", "", "", "point", "delivered", "", "", validity(1)),
                "IN_DROP_POINT - CON DELIVERED EN TEC", 1, true);
        assertCase(row("IN_DROP_POINT", "CON TRACKING", "", "", "", "", "", "", validity(1)),
                "IN_DROP_POINT - SIN FECHA EN TEC", 2, true);
        assertCase(row("IN_TRANSIT", "CON TRACKING", "", "collected", "point", "delivered", "", "", validity(1)),
                "IN_TRANSIT - CON DELIVERED EN TEC", 1, true);
        assertCase(row("IN_TRANSIT", "CON TRACKING", "", "collected", "point", "", "", "", validity(1)),
                "IN_TRANSIT - CON IN_DROP_POINT EN TEC", 1, true);
        assertCase(row("IN_TRANSIT", "SIN TRACKING", "", "", "", "", "", "", validity(1)),
                "IN_TRANSIT - SIN TRACKING", 2, true);
        assertCase(row("IN_TRANSIT", "CON TRACKING", "", "", "", "", "", "", validity(1)),
                "IN_TRANSIT - SIN COLLECTED EN TEC", 2, true);
        assertCase(row("DELIVERED", "CON TRACKING", "", "", "", "", "", "", validity(1)),
                "DELIVERED - SIN FECHA EN TEC", 2, true);
        assertCase(row("SHIPPED", "SIN TRACKING", "", "", "", "", "", "", validity(1)),
                "SHIPPED - SIN TRACKING", 2, true);
        assertCase(row("LOST", "CON TRACKING", "", "", "", "delivered", "", "", validity(1)),
                "LOST - CON ENTREGA EN TEC", 1, true);
        assertCase(row("CREATED", "CON TRACKING", "", "", "", "", "", "", validity(1)),
                "CREATED - CON TRACKING", 1, true);
        assertCase(row("ACCEPTED", "SIN TRACKING", "", "", "", "", "", "", validity(1)),
                "ACCEPTED - SIN TRACKING", 3, true);
        assertCase(row("ACCEPTED", "CON TRACKING", "", "", "", "", "", "", validity(1)),
                "ACCEPTED - CON TRACKING SIN DELIVERED EN TEC", 2, true);
    }

    @Test void detectsAutomaticCancellationDepositedInsideRealWindow() {
        assertCase(row("CANCELLED", "CON TRACKING", "AUTO", "2026-01-01T02:00:00Z", "", "",
                        "2026-01-01T01:00:00Z", "2026-01-02T00:00:00Z", validity(1)),
                "CANCELLED AUTO - PAQUETE EN PLAZO", 1, true);
    }

    @Test void classifiesValiditiesInPythonOrder() {
        int[] values = validity(1);
        values[2] = 1;
        values[7] = 1;
        assertCase(row("UNKNOWN", "", "", "", "", "", "", "", values), "OK - DELIVERED", 99, false);
    }

    @Test void validityNotReceivedZeroTakesPriorityOverResidualRules() {
        assertCase(row("UNKNOWN", "", "", "", "", "", "", "", validity(0)),
                "RECEIVED - REVISIÓN MANUAL", 4, true);
    }

    @Test void validityNoTecProducesOkSinTec() {
        int[] values = validity(1);
        values[9] = 1;
        assertCase(row("UNKNOWN", "", "", "", "", "", "", "", values), "OK - SIN TEC", 99, false);
    }

    @Test void treatsPythonEmptySentinelsAsEmptyAndParsesOffsetNaively() {
        assertThat(CuadreTecClassifier.has(" NaN ")).isFalse();
        assertThat(CuadreTecClassifier.has("value")).isTrue();
        assertThat(CuadreTecClassifier.parseLocal("2026-01-01T10:00:00Z"))
                .isEqualTo(CuadreTecClassifier.parseLocal("2026-01-01T10:00:00"));
    }

    private void assertCase(CuadreTecRow row, String name, int priority, boolean mismatched) {
        assertThat(classifier.classify(row)).isEqualTo(new CuadreTecClassification(name, priority, mismatched));
    }

    private static int[] validity(int notReceived) {
        int[] values = new int[10];
        values[6] = notReceived;
        return values;
    }

    private static CuadreTecRow row(String status, String tracking, String cancelType, String collected,
            String inDropPoint, String delivered, String inDropOff, String windowEnd, int[] v) {
        return new CuadreTecRow("1", "", status, "", 0, false, tracking, "", "", windowEnd, "", "",
                inDropOff, collected, inDropPoint, delivered, cancelType, "", "",
                v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], Map.of());
    }
}
