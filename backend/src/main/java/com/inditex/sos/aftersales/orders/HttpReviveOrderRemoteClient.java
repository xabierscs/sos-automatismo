package com.inditex.sos.aftersales.orders;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.config.AftersalesProperties;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.Map;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.springframework.stereotype.Component;

@Component
class HttpReviveOrderRemoteClient implements ReviveOrderRemoteClient {
    private static final String REVIVE_BASE_URL = "https://resell-shop.zara.com";
    private final AftersalesProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    HttpReviveOrderRemoteClient(AftersalesProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = buildHttpClient(properties);
    }

    @Override
    public void updateTracking(String orderId, String sessionCookie, boolean synchronize) throws Exception {
        String suffix = synchronize ? "?syncroOrder=true" : "";
        URI uri = URI.create(properties.getBaseUrl()
                + "/resaftsrva/api/resaftprx/itxrest/4/private/resell/tracking" + suffix);
        String body = objectMapper.writeValueAsString(Map.of("orderId", orderId, "status", "IN_TRANSIT"));
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(properties.getRequestTimeout())
                .header("Content-Type", "application/json")
                .header("Cookie", sessionCookie)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        send(request, "tracking Aftersales");
    }

    @Override
    public void revive(String orderId, int storeId) throws Exception {
        String encodedOrder = URLEncoder.encode(orderId, StandardCharsets.UTF_8);
        URI uri = URI.create(REVIVE_BASE_URL + "/api/v1/admin/debug/orders/revive-order/"
                + encodedOrder + "?storeId=" + storeId);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(properties.getRequestTimeout())
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        send(request, "revive-order");
    }

    private void send(HttpRequest request, String operation) throws Exception {
        HttpResponse<String> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException(operation + " respondio HTTP " + response.statusCode());
        }
    }

    private static HttpClient buildHttpClient(AftersalesProperties properties) {
        HttpClient.Builder builder = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(properties.getRequestTimeout());
        if (!properties.isAllowInsecureTls()) return builder.build();
        try {
            TrustManager[] trustManagers = {new X509TrustManager() {
                public void checkClientTrusted(X509Certificate[] chain, String authType) { }
                public void checkServerTrusted(X509Certificate[] chain, String authType) { }
                public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            }};
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, trustManagers, new SecureRandom());
            SSLParameters parameters = new SSLParameters();
            parameters.setEndpointIdentificationAlgorithm("");
            return builder.sslContext(context).sslParameters(parameters).build();
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo configurar TLS para revivir pedidos", exception);
        }
    }
}
