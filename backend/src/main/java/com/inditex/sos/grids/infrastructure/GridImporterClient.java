package com.inditex.sos.grids.infrastructure;

import com.inditex.sos.config.ConnectionProperties;
import com.inditex.sos.connection.domain.ServiceName;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class GridImporterClient {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private final ConnectionProperties properties;

    public GridImporterClient(ConnectionProperties properties) {
        this.properties = properties;
    }

    private String baseUrl() {
        int port = properties.getTunnels().stream()
                .filter(tunnel -> tunnel.getService() == ServiceName.IMPORTER)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("El tunel Importer no esta configurado"))
                .getLocalPort();
        return "http://127.0.0.1:" + port + "/api/v1/admin/search/products";
    }

    public String indexProducts(int externalStoreId, List<Long> ids) throws IOException, InterruptedException {
        return post("/index-by-id-list?externalStoreId=" + externalStoreId, idsBody(ids), Duration.ofMinutes(1));
    }

    public String indexGroups(int externalStoreId, List<Long> ids) throws IOException, InterruptedException {
        return post("/index-groups-by-id-list?externalStoreId=" + externalStoreId, idsBody(ids), Duration.ofMinutes(1));
    }

    public String cleanProducts(int externalStoreId) throws IOException, InterruptedException {
        return post("/clean-product-index?externalStoreId=" + externalStoreId, "", Duration.ofMinutes(60));
    }

    public String cleanGroups(int externalStoreId) throws IOException, InterruptedException {
        return post("/clean-group-index?externalStoreId=" + externalStoreId, "", Duration.ofMinutes(60));
    }

    private String post(String path, String body, Duration timeout) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(body.isEmpty() ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new GridImporterException(response.statusCode(), response.body());
        }
        return response.body();
    }

    private static String idsBody(List<Long> ids) {
        return "{\"productIds\":[" + ids.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse("") + "]}";
    }

    public static class GridImporterException extends IOException {
        private final int statusCode;

        GridImporterException(int statusCode, String body) {
            super("HTTP " + statusCode + (body == null || body.isBlank() ? "" : " - " + body));
            this.statusCode = statusCode;
        }

        public int statusCode() { return statusCode; }
    }
}
