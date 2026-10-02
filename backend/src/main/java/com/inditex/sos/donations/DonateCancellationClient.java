package com.inditex.sos.donations;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.config.DonateCancellationProperties;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyStore;
import java.util.List;
import java.util.Map;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class DonateCancellationClient {
    private final DonateCancellationProperties properties;
    private final ObjectMapper mapper;
    private final HttpClient client;

    @Autowired
    public DonateCancellationClient(DonateCancellationProperties properties, ObjectMapper mapper) {
        this(properties, mapper, buildHttpClient(properties));
    }

    DonateCancellationClient(DonateCancellationProperties properties, ObjectMapper mapper, HttpClient client) {
        this.properties = properties;
        this.mapper = mapper;
        this.client = client;
    }

    public ApiResponse queryOrder(String orderId, String apiKey) {
        long numericOrder;
        try { numericOrder = Long.parseLong(orderId); }
        catch (NumberFormatException exception) { throw new IllegalArgumentException("ORDER_ID no valido: " + orderId); }
        Object body = Map.of("collection", "DonateOnlineCollection", "aggregation", List.of(
                Map.of("$match", Map.of("_id", numericOrder)), Map.of("$limit", 1)));
        return send(properties.getRetoolUrl(), "POST", Map.of("X-Workflow-Api-Key", apiKey), body, true);
    }

    public ApiResponse cancel(String orderId, String storeId, String authorization) {
        String url = properties.getCancelUrl().replace("{storeId}", storeId).replace("{order}", orderId);
        return sendDiscardingBody(url, "PATCH", Map.of("Authorization", basic(authorization)));
    }

    public ApiResponse credit(String creditId, String authorization) {
        return send(properties.getCreditUrl().replace("{creditId}", creditId), "GET",
                Map.of("Authorization", basic(authorization)), null, true);
    }

    private ApiResponse send(String url, String method, Map<String, String> headers, Object body,
            boolean jsonRequired) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url)).timeout(properties.getRequestTimeout())
                    .header("Content-Type", "application/json");
            headers.forEach(builder::header);
            String payload = body == null ? "" : mapper.writeValueAsString(body);
            HttpRequest.BodyPublisher publisher = body == null
                    ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(payload);
            HttpResponse<String> response = client.send(builder.method(method, publisher).build(),
                    HttpResponse.BodyHandlers.ofString());
            JsonNode json = parseResponse(response.body(), jsonRequired && successful(response.statusCode()));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ApiException(response.statusCode(), "HTTP " + response.statusCode() + responseMessage(json));
            }
            return new ApiResponse(response.statusCode(), json);
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo comunicar con el servicio: " + safeMessage(exception), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("La peticion fue interrumpida", exception);
        }
    }

    private ApiResponse sendDiscardingBody(String url, String method, Map<String, String> headers) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url)).timeout(properties.getRequestTimeout())
                    .header("Content-Type", "application/json");
            headers.forEach(builder::header);
            HttpResponse<Void> response = client.send(builder.method(method, HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.discarding());
            if (!successful(response.statusCode())) {
                throw new ApiException(response.statusCode(), "HTTP " + response.statusCode());
            }
            return new ApiResponse(response.statusCode(), mapper.createObjectNode());
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo comunicar con el servicio: " + safeMessage(exception), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("La peticion fue interrumpida", exception);
        }
    }

    private JsonNode parseResponse(String body, boolean required) {
        if (body == null || body.isBlank()) return mapper.createObjectNode();
        try {
            return mapper.readTree(body);
        } catch (IOException exception) {
            if (required) throw new IllegalStateException("El servicio devolvio una respuesta JSON no valida", exception);
            return mapper.createObjectNode();
        }
    }

    private static boolean successful(int statusCode) {
        return statusCode >= 200 && statusCode < 300;
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }

    private static HttpClient buildHttpClient(DonateCancellationProperties properties) {
        HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(properties.getRequestTimeout());
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) return builder.build();
        try {
            KeyStore windowsRoots = KeyStore.getInstance("Windows-ROOT");
            windowsRoots.load(null, null);
            TrustManagerFactory trustManagers = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
            trustManagers.init(windowsRoots);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, trustManagers.getTrustManagers(), null);
            return builder.sslContext(context).build();
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo cargar el almacen de certificados de Windows", exception);
        }
    }

    private static String basic(String value) {
        return value.regionMatches(true, 0, "Basic ", 0, 6) ? value : "Basic " + value;
    }

    private static String responseMessage(JsonNode body) {
        String message = body.path("message").asText();
        return message.isBlank() ? "" : ": " + message;
    }

    public record ApiResponse(int statusCode, JsonNode body) { }
    public static final class ApiException extends RuntimeException {
        private final int statusCode;
        ApiException(int statusCode, String message) { super(message); this.statusCode = statusCode; }
        public int statusCode() { return statusCode; }
    }
}
