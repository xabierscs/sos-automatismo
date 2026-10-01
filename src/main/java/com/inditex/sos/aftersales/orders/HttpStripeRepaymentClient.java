package com.inditex.sos.aftersales.orders;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.config.StripeProperties;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
class HttpStripeRepaymentClient implements StripeRepaymentClient {
    private final StripeProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    HttpStripeRepaymentClient(StripeProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(properties.getRequestTimeout()).build();
    }

    @Override
    public String createProduct(String orderId, String token, String idempotencyKey) throws Exception {
        JsonNode response = post("/v1/products", Map.of("name", "Zara Resell Order " + orderId), token, idempotencyKey);
        return requiredText(response, "id", "Stripe no devolvio el product id");
    }

    @Override
    public String createPrice(String productId, long amount, String currency, String token, String idempotencyKey)
            throws Exception {
        JsonNode response = post("/v1/prices", Map.of("product", productId,
                "unit_amount", String.valueOf(amount), "currency", currency.toLowerCase(Locale.ROOT)),
                token, idempotencyKey);
        return requiredText(response, "id", "Stripe no devolvio el price id");
    }

    @Override
    public void setDefaultPrice(String productId, String priceId, String token, String idempotencyKey)
            throws Exception {
        post("/v1/products/" + encode(productId), Map.of("default_price", priceId), token, idempotencyKey);
    }

    @Override
    public String createPaymentLink(String priceId, boolean disableAutomaticTax, String token,
            String idempotencyKey) throws Exception {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("line_items[0][price]", priceId);
        form.put("line_items[0][quantity]", "1");
        form.put("restrictions[completed_sessions][limit]", "1");
        if (disableAutomaticTax) form.put("automatic_tax[enabled]", "false");
        JsonNode response = post("/v1/payment_links", form, token, idempotencyKey);
        return requiredText(response, "url", "Stripe no devolvio el payment link");
    }

    private JsonNode post(String path, Map<String, String> form, String token, String idempotencyKey) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(properties.getBaseUrl() + path))
                .timeout(properties.getRequestTimeout())
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Idempotency-Key", idempotencyKey)
                .POST(HttpRequest.BodyPublishers.ofString(form(form), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException(stripeError(response));
        }
        return objectMapper.readTree(response.body());
    }

    private String stripeError(HttpResponse<String> response) {
        try {
            String message = objectMapper.readTree(response.body()).at("/error/message").asText();
            if (!message.isBlank()) return "Stripe respondio HTTP " + response.statusCode() + ": " + message;
        } catch (Exception ignored) { }
        return "Stripe respondio HTTP " + response.statusCode();
    }

    private static String form(Map<String, String> values) {
        return values.entrySet().stream().map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                .collect(Collectors.joining("&"));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String requiredText(JsonNode node, String field, String message) {
        String value = node.path(field).asText();
        if (value.isBlank()) throw new IllegalStateException(message);
        return value;
    }
}
