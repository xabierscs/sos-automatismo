package com.inditex.sos.postsales.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.config.PostSalesReconciliationProperties;
import com.inditex.sos.aftersales.WindowsCredentialManager;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class RetoolPostSalesClient {
    private static final String COLLECTION = "ResellOrdersCollectionV2";
    private static final String CREDENTIAL_TARGET = "SOS-Automatismo-Retool";
    private final PostSalesReconciliationProperties properties;
    private final ObjectMapper mapper;
    private final WindowsCredentialManager credentialManager;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    public RetoolPostSalesClient(PostSalesReconciliationProperties properties, ObjectMapper mapper,
            WindowsCredentialManager credentialManager) {
        this.properties = properties;
        this.mapper = mapper;
        this.credentialManager = credentialManager;
    }

    public int count() {
        JsonNode rows = query(List.of(match(), Map.of("$count", "total")));
        return rows.isEmpty() ? 0 : rows.path(0).path("total").asInt();
    }

    public List<MongoOrder> page(int skip) {
        Map<String, Object> projection = Map.of("orderId", 1, "groupOrderId", 1, "externalStatus", 1,
                "milestoneDates.placedAt", 1, "_id", 0);
        JsonNode rows = query(List.of(match(), Map.of("$project", projection),
                Map.of("$sort", Map.of("milestoneDates.placedAt", -1)), Map.of("$skip", skip),
                Map.of("$limit", properties.getPageSize())));
        List<MongoOrder> result = new ArrayList<>();
        rows.forEach(row -> {
            String orderId = text(row, "orderId");
            if (!orderId.isBlank()) result.add(new MongoOrder(orderId, text(row, "groupOrderId"),
                    text(row.path("milestoneDates"), "placedAt"), text(row, "externalStatus")));
        });
        return result;
    }

    private JsonNode query(List<Map<String, Object>> pipeline) {
        String apiKey = properties.getWorkflowApiKey().isBlank()
                ? credentialManager.read(CREDENTIAL_TARGET).map(WindowsCredentialManager.Credential::password).orElse("")
                : properties.getWorkflowApiKey();
        apiKey = apiKey.strip();
        if (apiKey.isBlank()) {
            throw new IllegalStateException("La API key de Retool para Cuadre Postventa no está configurada");
        }
        if (!apiKey.matches("retool_wk_[A-Za-z0-9]+")) {
            throw new IllegalStateException("La API key de Retool no es válida. Vuelve a guardarla con configure-credentials.bat");
        }
        try {
            String body = mapper.writeValueAsString(Map.of("collection", COLLECTION, "query", pipeline));
            HttpRequest request = HttpRequest.newBuilder(URI.create(properties.getWorkflowUrl()))
                    .timeout(Duration.ofSeconds(90)).header("Content-Type", "application/json")
                    .header("X-Workflow-Api-Key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Retool respondió HTTP " + response.statusCode());
            }
            JsonNode root = mapper.readTree(response.body());
            if (root.isArray()) return root;
            for (String field : List.of("body", "data", "results")) {
                JsonNode candidate = root.path(field);
                if (candidate.isArray()) return candidate;
                if (candidate.path("body").isArray()) return candidate.path("body");
            }
            return mapper.createArrayNode();
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo leer la respuesta de Retool", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("La consulta a Retool fue interrumpida", exception);
        }
    }

    private static Map<String, Object> match() {
        return Map.of("$match", Map.of("orderId", Map.of("$not", Map.of("$regex", "^9")),
                "milestoneDates.placedAt", Map.of("$gt", Map.of("$date", "2023-09-06T18:00:00.000Z"))));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.has("$date")) value = value.path("$date");
        return value.isMissingNode() || value.isNull() ? "" : value.asText();
    }

    public record MongoOrder(String orderId, String groupOrderId, String placedAt, String status) { }
}
