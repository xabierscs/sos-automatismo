package com.inditex.sos.cuadretec.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.cuadretec.domain.CuadreTecClassification;
import com.inditex.sos.cuadretec.domain.CuadreTecClassifier;
import com.inditex.sos.cuadretec.domain.CuadreTecRow;
import com.inditex.sos.cuadretec.infrastructure.CuadreTecRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class CuadreTecBaselineImporter implements ApplicationRunner {
    private final ObjectMapper mapper;
    private final CuadreTecClassifier classifier;
    private final CuadreTecRepository repository;
    private final String baselinePath;

    public CuadreTecBaselineImporter(ObjectMapper mapper, CuadreTecClassifier classifier,
            CuadreTecRepository repository,
            @Value("${sos.cuadre-tec.baseline-import:}") String baselinePath) {
        this.mapper = mapper;
        this.classifier = classifier;
        this.repository = repository;
        this.baselinePath = baselinePath;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!baselinePath.isBlank()) importBaseline(Path.of(baselinePath));
    }

    public void importBaseline(Path source) {
        Path normalized = source.toAbsolutePath().normalize();
        if (!Files.isRegularFile(normalized)) throw new IllegalArgumentException("Baseline no encontrado: " + normalized);
        try {
            JsonNode root = mapper.readTree(normalized.toFile());
            if (!root.isArray() || root.isEmpty()) throw new IllegalArgumentException("El baseline debe ser un array no vacío");
            List<CuadreTecRow> rows = new ArrayList<>(root.size());
            for (JsonNode node : root) rows.add(toRow(node));
            repository.replaceBaseline(List.copyOf(rows));
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo leer el baseline " + normalized, exception);
        }
    }

    private CuadreTecRow toRow(JsonNode node) {
        Map<String, Object> raw = mapper.convertValue(node, new TypeReference<>() { });
        Map<String, Object> extra = new java.util.LinkedHashMap<>();
        raw.forEach((key, value) -> { if (value != null) extra.put(key, value); });
        CuadreTecRow row = new CuadreTecRow(text(node, "orderId", "ORDER_ID"),
                text(node, "comentario", "COMENTARIO"), text(node, "orderStatus", "ORDER_STATUS"),
                text(node, "caso", "CASO"), integer(node, "prioridad", "priority", "PRIORITY"),
                integer(node, "is_descuadrado", "mismatched", "IS_DESCUADRADO") != 0,
                text(node, "tracking", "TRACKING"), text(node, "storeName", "STORE_NAME"),
                text(node, "placedAt", "PLACED_AT"), text(node, "windowEnd", "WINDOW_END"),
                text(node, "groupOrderId", "GROUP_ORDER_ID"), text(node, "trackingNumber", "TRACKING_NUMBER"),
                text(node, "inDropOff", "IN_DROP_OFF"), text(node, "collected", "COLLECTED"),
                text(node, "inDropPoint", "IN_DROP_POINT"), text(node, "delivered", "DELIVERED"),
                text(node, "cancelType", "cancelT", "CANCEL_T", "CANCEL_TYPE"), text(node, "url", "URL"),
                text(node, "codRecogida", "COD_RECOGIDA"), integer(node, "validityAccepted", "VALIDITY_ACCEPTED"),
                integer(node, "validityInTransit", "VALIDITY_IN_TRANSIT"),
                integer(node, "validityCancelled", "VALIDITY_CANCELLED"),
                integer(node, "validityInReIndValid", "VALIDITY_IN_RE_IND_VALID"),
                integer(node, "validityShipped", "VALIDITY_SHIPPED"),
                integer(node, "validityCreated", "VALIDITY_CREATED"),
                integer(node, "validityNotReceived", "VALIDITY_NOT_RECEIVED"),
                integer(node, "validityDelivered", "VALIDITY_DELIVERED"),
                integer(node, "validityLost", "VALIDITY_LOST"), integer(node, "validityNoTec", "VALIDITY_NO_TEC"), extra);
        if (!row.caso().isBlank()) return row;
        CuadreTecClassification classification = classifier.classify(row);
        return row.classified(classification);
    }

    private static String text(JsonNode node, String... names) {
        for (String name : names) if (node.hasNonNull(name)) return node.get(name).asText("");
        return "";
    }

    private static int integer(JsonNode node, String... names) {
        for (String name : names) if (node.hasNonNull(name)) return node.get(name).asInt(0);
        return 0;
    }
}
