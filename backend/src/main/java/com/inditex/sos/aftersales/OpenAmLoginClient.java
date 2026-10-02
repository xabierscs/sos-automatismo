package com.inditex.sos.aftersales;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.config.AftersalesProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class OpenAmLoginClient {
    private static final Logger LOGGER = LoggerFactory.getLogger(OpenAmLoginClient.class);
    private static final String API_VERSION = "resource=2.0, protocol=1.0";
    private final AftersalesProperties properties;
    private final AftersalesCredentialsProvider credentialsProvider;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenAmLoginClient(AftersalesProperties properties, ObjectMapper objectMapper,
            AftersalesCredentialsProvider credentialsProvider) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.credentialsProvider = credentialsProvider;
        this.httpClient = buildHttpClient(properties);
    }

    public AftersalesSession login() {
        AftersalesCredentialsProvider.Credentials credentials = credentialsProvider.find()
                .orElseThrow(() -> new LoginException("Credenciales Aftersales no configuradas"));

        Map<String, String> cookies = new LinkedHashMap<>();
        LOGGER.info("Aftersales login: iniciando flujo OAuth");
        RawResponse response = raw(URI.create(properties.getBaseUrl() + properties.getLoginPath()), cookies);
        URI authorizeUri = response.location()
                .orElseThrow(() -> new LoginException("Aftersales no redirigio a OpenAM"));
        if (!"auth.inditex.com".equalsIgnoreCase(authorizeUri.getHost())) {
            throw new LoginException("La redireccion de autenticacion no apunta a OpenAM");
        }

        LOGGER.info("Aftersales login: procesando callbacks OpenAM");
        JsonNode authentication = authenticate(null);
        int guard = 0;
        while (!hasCallback(authentication, "PasswordCallback")
                && token(authentication).isEmpty() && guard++ < 12) {
            if (hasCallback(authentication, "PollingWaitCallback")) {
                authentication = drainPolling(authentication);
                continue;
            }
            setCallbackValue(authentication, "NameCallback", credentials.username());
            authentication = authenticate(authentication);
        }

        if (hasCallback(authentication, "PasswordCallback")) {
            setCallbackValue(authentication, "PasswordCallback", credentials.password());
            setCallbackValue(authentication, "ConfirmationCallback", 0);
            authentication = authenticate(authentication);
        }
        authentication = drainPolling(authentication);

        guard = 0;
        while (token(authentication).isEmpty() && callbackCount(authentication) > 0
                && !hasCallback(authentication, "PasswordCallback")
                && !hasCallback(authentication, "NameCallback") && guard++ < 8) {
            authentication = drainPolling(authenticate(authentication));
        }

        Optional<String> token = token(authentication);
        if (token.isEmpty()) {
            throw new LoginException(
                    "Login OpenAM no completado. Callbacks: " + callbackTypes(authentication));
        }
        String openAmToken = token.get();
        cookies.put(properties.getOpenAmCookieName(), openAmToken);

        LOGGER.info("Aftersales login: token OpenAM obtenido; solicitando authorization code");
        response = raw(authorizeUri, cookies);
        URI location = response.location().orElse(null);
        guard = 0;
        while (location != null && !containsAuthorizationCode(location) && guard++ < 6) {
            response = raw(resolveAuthorizeLocation(response.uri(), location), cookies);
            location = response.location().orElse(null);
        }
        if (location == null || !containsAuthorizationCode(location)) {
            throw new LoginException("No se obtuvo el authorization code de OpenAM");
        }

        URI callback = location.isAbsolute()
                ? location : URI.create(properties.getBaseUrl()).resolve(location);
        LOGGER.info("Aftersales login: authorization code obtenido; ejecutando callback");
        response = raw(callback, cookies);
        location = response.location().orElse(null);
        guard = 0;
        while (!cookies.containsKey(properties.getSessionCookieName())
                && location != null && guard++ < 3) {
            response = raw(resolve(response.uri(), location), cookies);
            location = response.location().orElse(null);
        }

        String sessionValue = cookies.get(properties.getSessionCookieName());
        if (sessionValue == null || sessionValue.isBlank()) {
            throw new LoginException("No se obtuvo la cookie session de Aftersales");
        }
        Instant createdAt = Instant.now();
        LOGGER.info("Aftersales login: cookie session obtenida correctamente");
        return new AftersalesSession(openAmToken,
                properties.getSessionCookieName() + "=" + sessionValue,
                createdAt, createdAt.plus(properties.getSessionTtl()));
    }

    private JsonNode drainPolling(JsonNode authentication) {
        int polls = 0;
        while (hasCallback(authentication, "PollingWaitCallback")
                && token(authentication).isEmpty() && polls++ < 20) {
            long waitTime = pollingWaitTime(authentication);
            try {
                Thread.sleep(Math.min(waitTime, 5_000));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new LoginException("Login OpenAM interrumpido", exception);
            }
            authentication = authenticate(authentication);
        }
        return authentication;
    }

    private JsonNode authenticate(JsonNode body) {
        try {
            URI uri = URI.create(properties.getOpenAmUrl()
                    + "/json/realms/root/realms/" + properties.getRealm() + "/authenticate");
            HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                    .timeout(properties.getRequestTimeout())
                    .header("Content-Type", "application/json")
                    .header("Accept-API-Version", API_VERSION);
            if (body == null) {
                request.POST(HttpRequest.BodyPublishers.noBody());
            } else {
                request.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
            }
            HttpResponse<String> response = httpClient.send(
                    request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new LoginException("OpenAM respondio HTTP " + response.statusCode());
            }
            return objectMapper.readTree(response.body());
        } catch (LoginException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new LoginException("Fallo comunicando con OpenAM", exception);
        }
    }

    private RawResponse raw(URI uri, Map<String, String> cookies) {
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                    .timeout(properties.getRequestTimeout())
                    .header("User-Agent", "Mozilla/5.0")
                    .header("Accept", "*/*")
                    .GET();
            if (!cookies.isEmpty()) {
                request.header("Cookie", cookieHeader(cookies));
            }
            HttpResponse<Void> response = httpClient.send(
                    request.build(), HttpResponse.BodyHandlers.discarding());
            response.headers().allValues("set-cookie")
                    .forEach(value -> storeCookie(value, cookies));
            URI location = response.headers().firstValue("location")
                    .map(URI::create).orElse(null);
            return new RawResponse(uri, response.statusCode(), Optional.ofNullable(location));
        } catch (Exception exception) {
            throw new LoginException("Fallo OAuth Aftersales: " + rootMessage(exception), exception);
        }
    }

    private static void storeCookie(String header, Map<String, String> cookies) {
        String pair = header.split(";", 2)[0];
        int separator = pair.indexOf('=');
        if (separator > 0) {
            cookies.put(pair.substring(0, separator).trim(), pair.substring(separator + 1).trim());
        }
    }

    private static String cookieHeader(Map<String, String> cookies) {
        return cookies.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .reduce((left, right) -> left + "; " + right).orElse("");
    }

    private static URI resolve(URI current, URI location) {
        return location.isAbsolute() ? location : current.resolve(location);
    }

    private URI resolveAuthorizeLocation(URI current, URI location) {
        if (location.isAbsolute()) return location;
        if (location.getPath() != null && location.getPath().startsWith("/resaftsrva/")) {
            return URI.create(properties.getBaseUrl()).resolve(location);
        }
        return current.resolve(location);
    }

    private static boolean containsAuthorizationCode(URI uri) {
        return uri.getRawQuery() != null && ("&" + uri.getRawQuery()).matches(".*[?&]code=.*");
    }

    private static Optional<String> token(JsonNode node) {
        String value = node.path("tokenId").asText("");
        return value.isBlank() ? Optional.empty() : Optional.of(value);
    }

    private static boolean hasCallback(JsonNode node, String type) {
        for (JsonNode callback : node.path("callbacks")) {
            if (type.equals(callback.path("type").asText())) return true;
        }
        return false;
    }

    private static int callbackCount(JsonNode node) {
        return node.path("callbacks").size();
    }

    private static String callbackTypes(JsonNode node) {
        StringBuilder types = new StringBuilder();
        for (JsonNode callback : node.path("callbacks")) {
            if (!types.isEmpty()) types.append(',');
            types.append(callback.path("type").asText());
        }
        return types.toString();
    }

    private static void setCallbackValue(JsonNode node, String type, Object value) {
        for (JsonNode callback : node.path("callbacks")) {
            if (type.equals(callback.path("type").asText()) && callback.path("input").size() > 0) {
                if (value instanceof Integer integer) {
                    ((com.fasterxml.jackson.databind.node.ObjectNode) callback.path("input").get(0))
                            .put("value", integer);
                } else {
                    ((com.fasterxml.jackson.databind.node.ObjectNode) callback.path("input").get(0))
                            .put("value", value.toString());
                }
            }
        }
    }

    private static long pollingWaitTime(JsonNode node) {
        for (JsonNode callback : node.path("callbacks")) {
            if (!"PollingWaitCallback".equals(callback.path("type").asText())) continue;
            for (JsonNode output : callback.path("output")) {
                if ("waitTime".equals(output.path("name").asText())) {
                    return output.path("value").asLong(1_500);
                }
            }
        }
        return 1_500;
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

    private static String rootMessage(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null) root = root.getCause();
        String message = root.getMessage();
        return message == null || message.isBlank() ? root.getClass().getSimpleName() : message;
    }

    private record RawResponse(URI uri, int status, Optional<URI> location) { }

    public static class LoginException extends RuntimeException {
        public LoginException(String message) { super(message); }
        public LoginException(String message, Throwable cause) { super(message, cause); }
    }
}
