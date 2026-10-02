package com.inditex.sos.cuadretec.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.config.CuadreTecProperties;
import com.inditex.sos.cuadretec.domain.CuadreTecRow;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;

@Component
public class DataGravityClient {
    private static final Pattern AADSTS_CODE = Pattern.compile("AADSTS\\d+");
    private final CuadreTecProperties properties;
    private final CuadreTecCredentialsProvider credentials;
    private final ObjectMapper mapper;
    private final HttpClient client;
    private final AtomicBoolean active = new AtomicBoolean();
    private volatile Token token;

    @Autowired
    public DataGravityClient(CuadreTecProperties properties, CuadreTecCredentialsProvider credentials,
            ObjectMapper mapper) {
        this(properties, credentials, mapper,
                HttpClient.newBuilder().connectTimeout(properties.getRequestTimeout()).build());
    }

    DataGravityClient(CuadreTecProperties properties, CuadreTecCredentialsProvider credentials,
            ObjectMapper mapper, HttpClient client) {
        this.properties = properties;
        this.credentials = credentials;
        this.mapper = mapper;
        this.client = client;
    }

    public void activate() { active.set(true); }

    public synchronized void deactivate() {
        active.set(false);
        token = null;
    }

    public boolean isActive() { return active.get(); }

    public long healthCount() {
        requireActive();
        return count();
    }

    public List<CuadreTecRow> download(BiConsumer<Long, Integer> progress) {
        requireActive();
        long total = count();
        if (total == 0) {
            progress.accept(0L, 100);
            return List.of();
        }
        if (total > Integer.MAX_VALUE) throw new IllegalStateException("DataGravity devolvió demasiados registros");
        List<CuadreTecRow> rows = new ArrayList<>((int) Math.min(total, 100_000));
        JsonNode data = responseData(postData("?limit=" + total, "{}"));
        if (!data.isArray()) throw new IllegalStateException("DataGravity no devolvió una lista de pedidos");
        for (JsonNode node : data) rows.add(toRow(node));
        progress.accept((long) rows.size(), 99);
        if (rows.size() != total) throw new IllegalStateException(
                "DataGravity indicó " + total + " registros pero devolvió " + rows.size());
        return List.copyOf(rows);
    }

    private long count() {
        JsonNode root = postData("?limit=1", "{\"fields\":[\"COUNT() AS 'total'\"]}");
        JsonNode data = responseData(root);
        if (!data.isArray() || data.isEmpty()) return 0;
        JsonNode first = data.get(0);
        JsonNode value = first.has("total") ? first.get("total") : first.elements().next();
        return value.asLong();
    }

    private static JsonNode responseData(JsonNode root) {
        JsonNode data = root.path("data");
        return data.isObject() && data.path("data").isArray() ? data.path("data") : data;
    }

    private JsonNode postData(String suffix, String body) {
        requireActive();
        try {
            return postDataOnce(suffix, body);
        } catch (HttpStatusException exception) {
            if (!"DataGravity".equals(exception.service)
                    || (exception.statusCode != 401 && exception.statusCode != 403)) throw exception;
            invalidateToken();
            return postDataOnce(suffix, body);
        }
    }

    private JsonNode postDataOnce(String suffix, String body) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(properties.getDataUrl() + suffix))
                .timeout(properties.getRequestTimeout()).header("Authorization", "Bearer " + accessToken())
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return send(request, "DataGravity");
    }

    private synchronized String accessToken() {
        requireActive();
        if (token != null && Instant.now().isBefore(token.expiresAt().minusSeconds(60))) return token.value();
        CuadreTecCredentialsProvider.Credentials value = credentials.get();
        String form = form("client_id", value.clientId()) + "&" + form("client_secret", value.clientSecret())
                + "&" + form("resource", value.resource()) + "&grant_type=client_credentials";
        HttpRequest request = HttpRequest.newBuilder(URI.create(properties.getTokenUrl()))
                .timeout(properties.getRequestTimeout()).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        JsonNode response = send(request, "OAuth");
        String accessToken = response.path("access_token").asText("");
        if (accessToken.isBlank()) throw new IllegalStateException("OAuth no devolvió access_token");
        token = new Token(accessToken, Instant.now().plusSeconds(Math.max(61, response.path("expires_in").asLong(3600))));
        return accessToken;
    }

    private JsonNode send(HttpRequest request, String name) {
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new HttpStatusException(name, response.statusCode(), oauthError(name, response.body()));
            }
            return mapper.readTree(response.body());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Petición " + name + " interrumpida", exception);
        } catch (IOException exception) { throw new IllegalStateException("No se pudo consultar " + name, exception); }
    }

    private synchronized void invalidateToken() { token = null; }

    private void requireActive() {
        if (!active.get()) throw new IllegalStateException("DataGravity no está activo");
    }

    private CuadreTecRow toRow(JsonNode node) {
        Map<String, Object> extra = mapper.convertValue(node, new com.fasterxml.jackson.core.type.TypeReference<>() {});
        return new CuadreTecRow(text(node, "orderId", "ORDER_ID"), text(node, "comentario", "COMENTARIO"),
                text(node, "orderStatus", "ORDER_STATUS"), text(node, "caso", "CASO"), integer(node, "prioridad", "priority", "PRIORITY"), false,
                text(node, "tracking", "TRACKING"), text(node, "storeName", "STORE_NAME"), text(node, "placedAt", "PLACED_AT"),
                text(node, "windowEnd", "WINDOW_END"), text(node, "groupOrderId", "GROUP_ORDER_ID"),
                text(node, "trackingNumber", "TRACKING_NUMBER"), text(node, "inDropOff", "IN_DROP_OFF"),
                text(node, "collected", "COLLECTED"), text(node, "inDropPoint", "IN_DROP_POINT"),
                text(node, "delivered", "DELIVERED"), text(node, "cancelType", "cancelT", "CANCEL_T", "CANCEL_TYPE"),
                text(node, "url", "URL"), text(node, "codRecogida", "COD_RECOGIDA"), integer(node, "validityAccepted", "VALIDITY_ACCEPTED"),
                integer(node, "validityInTransit", "VALIDITY_IN_TRANSIT"), integer(node, "validityCancelled", "VALIDITY_CANCELLED"),
                integer(node, "validityInReIndValid", "VALIDITY_IN_RE_IND_VALID"), integer(node, "validityShipped", "VALIDITY_SHIPPED"),
                integer(node, "validityCreated", "VALIDITY_CREATED"), integer(node, "validityNotReceived", "VALIDITY_NOT_RECEIVED"),
                integer(node, "validityDelivered", "VALIDITY_DELIVERED"), integer(node, "validityLost", "VALIDITY_LOST"),
                integer(node, "validityNoTec", "VALIDITY_NO_TEC"), extra);
    }

    private static String text(JsonNode node, String... names) {
        for (String name : names) if (node.hasNonNull(name)) return node.get(name).asText("");
        return "";
    }
    private static int integer(JsonNode node, String... names) {
        for (String name : names) if (node.hasNonNull(name)) return node.get(name).asInt(0);
        return 0;
    }
    private static String form(String name, String value) { return name + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private String oauthError(String name, String body) {
        if (!"OAuth".equals(name)) return "";
        try {
            String description = mapper.readTree(body).path("error_description").asText("");
            Matcher matcher = AADSTS_CODE.matcher(description);
            if (!matcher.find()) return "";
            return switch (matcher.group()) {
                case "AADSTS7000215" -> "Client secret inválido: configure el Value del secreto, no el Secret ID";
                case "AADSTS7000222" -> "Client secret de DataGravity caducado";
                case "AADSTS700016" -> "Client ID de DataGravity no encontrado en el tenant";
                default -> "OAuth rechazado (" + matcher.group() + ")";
            };
        } catch (IOException exception) {
            return "";
        }
    }
    private record Token(String value, Instant expiresAt) {}
    private static final class HttpStatusException extends IllegalStateException {
        private final String service;
        private final int statusCode;
        private HttpStatusException(String name, int statusCode, String detail) {
            super(detail.isBlank() ? name + " respondió HTTP " + statusCode : detail);
            this.service = name;
            this.statusCode = statusCode;
        }
    }
}
