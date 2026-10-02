package com.inditex.sos.aftersales.orders;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.aftersales.AftersalesSession;
import com.inditex.sos.aftersales.AftersalesSessionService;
import com.inditex.sos.config.AftersalesProperties;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.springframework.stereotype.Service;

@Service
public class AftersalesOrderService {
    private static final String STORE = "1111";
    private static final String APP_CLIENT_ID = "RESAFTSRVA-meccanoarteixo-za-pro-default";
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneOffset.UTC);
    private static final Map<Integer, Market> MARKETS = Map.ofEntries(
            Map.entry(10703, new Market("ZARA EK", 10701)),
            Map.entry(10705, new Market("ZARA EK", 10701)),
            Map.entry(11703, new Market("ZARA EK", 10701)),
            Map.entry(11709, new Market("ZARA EK", 10701)),
            Map.entry(11711, new Market("ZARA EK", 10701)),
            Map.entry(11702, new Market("ZARA EK", 10701)),
            Map.entry(10704, new Market("ZARA EK", 10701)),
            Map.entry(11707, new Market("ZARA EK", 10701)),
            Map.entry(11710, new Market("ZARA EK", 10701)),
            Map.entry(10706, new Market("ZARA UK", 10706)),
            Map.entry(10701, new Market("ZARA EK", 10701)),
            Map.entry(10702, new Market("ZARA EK", 10701)),
            Map.entry(11708, new Market("ZARA EK", 10701)),
            Map.entry(11737, new Market("ZARA EK", 10701)),
            Map.entry(11705, new Market("ZARA EK", 10701)),
            Map.entry(11706, new Market("ZARA EK", 10701)),
            Map.entry(11719, new Market("ZARA US", 11719)));

    private final AftersalesProperties properties;
    private final AftersalesSessionService sessionService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public AftersalesOrderService(AftersalesProperties properties,
            AftersalesSessionService sessionService, ObjectMapper objectMapper) {
        this.properties = properties;
        this.sessionService = sessionService;
        this.objectMapper = objectMapper;
        this.httpClient = buildHttpClient(properties);
    }

    public AnalyzeOrdersResponse analyze(List<String> orderIds) {
        List<String> distinctIds = orderIds.stream().map(String::trim).distinct().toList();
        AftersalesSession session = sessionService.ensureSession();
        boolean renewed = false;
        List<OrderAnalysis> orders = new ArrayList<>();
        for (String orderId : distinctIds) {
            try {
                FetchResult result = fetch(orderId, session.sessionCookie());
                if (result.expired()) {
                    sessionService.invalidate();
                    session = sessionService.ensureSession();
                    renewed = true;
                    result = fetch(orderId, session.sessionCookie());
                }
                orders.add(result.expired()
                        ? OrderAnalysis.error(orderId, "La sesion Aftersales ha caducado")
                        : result.success()
                                ? analyzeOrder(orderId, result.data())
                                : OrderAnalysis.error(orderId, "Aftersales respondio HTTP " + result.status()));
            } catch (Exception exception) {
                orders.add(OrderAnalysis.error(orderId, safeMessage(exception)));
            }
        }
        return new AnalyzeOrdersResponse(orders.size(), renewed, orders);
    }

    private FetchResult fetch(String orderId, String sessionCookie) throws Exception {
        URI uri = URI.create(properties.getBaseUrl()
                + "/resaftsrva/api/resaftprx/itxrest/4/private/resell/2/external/store/"
                + STORE + "/order/" + orderId);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(properties.getRequestTimeout())
                .header("User-Agent", "Mozilla/5.0")
                .header("Accept", "*/*")
                .header("x-itx-app-client-id", APP_CLIENT_ID)
                .header("x-itx-app-client-instance-id", "spa")
                .header("Referer", properties.getBaseUrl() + "/resaftsrva/web/client")
                .header("Cookie", sessionCookie)
                .GET().build();
        HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        int status = response.statusCode();
        boolean expired = status == 401 || status == 403 || (status >= 300 && status < 400);
        JsonNode data = null;
        if (!expired && !response.body().isBlank()) {
            try { data = objectMapper.readTree(response.body()); } catch (Exception ignored) { }
        }
        return new FetchResult(status, status >= 200 && status < 300, expired, data);
    }

    private static OrderAnalysis analyzeOrder(String orderId, JsonNode order) {
        if (order == null || !order.isObject()) return OrderAnalysis.error(orderId, "Respuesta no valida");
        Integer sourceStore = nullableInt(order.at("/store/storeId"));
        Market market = sourceStore == null ? null : MARKETS.get(sourceStore);
        if (market == null) return OrderAnalysis.error(orderId, "Mercado Aftersales no soportado");
        Instant placedAt = parseInstant(text(order.at("/milestoneDates/placedAt")));
        Instant cancelledAt = parseInstant(text(order.at("/cancellation/cancelledAt")));
        String cancellationReason = firstNonBlank(
                text(order.at("/cancellation/reason")), text(order.at("/cancellation/cancellationType")));
        OrderAnalysis.Amount amount = parseAmount(order.at("/orderOriginalPriceComposition/totalAmount"));
        boolean sendEmail = placedAt != null && cancelledAt != null
                && Duration.between(placedAt, cancelledAt).toDays() > 6;
        return new OrderAnalysis(orderId, "OK", null,
                text(order.path("groupOrderId")), market.name(), market.mainStore(),
                text(order.path("externalStatus")), format(placedAt), format(cancelledAt),
                cancellationReason, sendEmail, amountLabel(amount), amount,
                text(order.at("/tracking/trackingUrl")));
    }

    private static OrderAnalysis.Amount parseAmount(JsonNode node) {
        if (node == null || node.isMissingNode() || !node.hasNonNull("value")) return null;
        return new OrderAnalysis.Amount(node.path("value").asLong(),
                text(node.path("currency")), node.path("exponent").asInt(0));
    }

    private static String amountLabel(OrderAnalysis.Amount amount) {
        if (amount == null) return null;
        String value = BigDecimal.valueOf(amount.value(), amount.exponent())
                .setScale(amount.exponent()).toPlainString();
        return amount.currency() == null ? value : value + " " + amount.currency();
    }

    private static Instant parseInstant(String value) {
        if (value == null) return null;
        try { return Instant.parse(value); } catch (Exception ignored) { return null; }
    }

    private static String format(Instant value) { return value == null ? null : DATE_FORMAT.format(value); }
    private static String text(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() ? null : node.asText(null);
    }
    private static Integer nullableInt(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() ? null : node.asInt();
    }
    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : second;
    }
    private static String safeMessage(Exception exception) {
        return exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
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
            throw new IllegalStateException("No se pudo configurar TLS para Aftersales", exception);
        }
    }

    private record Market(String name, Integer mainStore) { }
    private record FetchResult(int status, boolean success, boolean expired, JsonNode data) { }
}
