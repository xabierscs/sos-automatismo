package com.inditex.sos.dailytasks;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.aftersales.WindowsCredentialManager;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JiraDailyTaskClient {
    static final String CREDENTIAL_TARGET = "SOS-Automatismo-Jira";
    private static final String ACTIVITY_KEY = "ACTI-19295";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private final ObjectMapper mapper;
    private final WindowsCredentialManager credentialManager;
    private final String requestUrl;
    private final String issueUrl;
    private final String configuredToken;
    private final HttpClient client;

    @Autowired
    public JiraDailyTaskClient(ObjectMapper mapper, WindowsCredentialManager credentialManager,
            @Value("${sos.jira.request-url}") String requestUrl,
            @Value("${sos.jira.issue-url}") String issueUrl,
            @Value("${sos.jira.token:}") String configuredToken) {
        this(mapper, credentialManager, requestUrl, issueUrl, configuredToken,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build());
    }

    JiraDailyTaskClient(ObjectMapper mapper, WindowsCredentialManager credentialManager,
            String requestUrl, String issueUrl, String configuredToken, HttpClient client) {
        this.mapper = mapper;
        this.credentialManager = credentialManager;
        this.requestUrl = requestUrl;
        this.issueUrl = issueUrl;
        this.configuredToken = configuredToken;
        this.client = client;
    }

    public List<DailyTaskTemplate> templates() {
        String date = LocalDate.now().format(DATE_FORMAT);
        return List.of(
                template("Informe Denuncias", "Informe denuncias Resell " + date),
                template("Cuadre Venta - Postventa", "Cuadre Venta - Postventa " + date),
                template("Reindexado grids descuadradas", "Reindexado grids descuadradas " + date),
                template("Revisión de productos (AMANDA)",
                        "Revisión de productos en AMANDA_PROCESSING, AMANDA_PROCESSING_GRID y PENDING_EVALUATION_AI " + date));
    }

    public String create(DailyTaskTemplate template) {
        Map<String, Object> fields = Map.of(
                "summary", template.summary(),
                "description", template.summary(),
                "customfield_19067", Map.of("id", "30825"),
                "customfield_24960", Map.of("id", "93979"),
                "customfield_24961", Map.of("id", "93286"),
                "customfield_18260", Map.of("name", "jsdsoportepreowned"));
        JsonNode response = send(requestUrl, "POST", Map.of(
                "serviceDeskId", "101",
                "requestTypeId", "8582",
                "requestFieldValues", fields));
        String issueKey = response.path("issueKey").asText();
        if (issueKey.isBlank()) issueKey = response.path("key").asText();
        if (issueKey.isBlank()) {
            throw new IllegalStateException("Jira no devolvió la clave de la solicitud creada");
        }
        return issueKey;
    }

    public void assignActivity(String issueKey) {
        send(issueUrl.replace("{issueKey}", issueKey), "PUT", Map.of("fields", Map.of(
                "customfield_47660", List.of(Map.of("key", ACTIVITY_KEY)))));
    }

    private JsonNode send(String url, String method, Object body) {
        String token = configuredToken.strip();
        if (token.isBlank()) {
            token = credentialManager.read(CREDENTIAL_TARGET)
                    .map(WindowsCredentialManager.Credential::password).orElse("").strip();
        }
        if (token.isBlank()) {
            throw new IllegalStateException("El token de Jira no está configurado. Ejecuta configure-credentials.bat");
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(45))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Jira respondió HTTP " + response.statusCode()
                        + responseMessage(response.body()));
            }
            return response.body().isBlank() ? mapper.createObjectNode() : mapper.readTree(response.body());
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo comunicar con Jira", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("La petición a Jira fue interrumpida", exception);
        }
    }

    private String responseMessage(String body) {
        if (body == null || body.isBlank()) return "";
        try {
            JsonNode root = mapper.readTree(body);
            String message = root.path("message").asText();
            return message.isBlank() ? "" : ": " + message;
        } catch (IOException ignored) {
            return "";
        }
    }

    private static DailyTaskTemplate template(String label, String summary) {
        return new DailyTaskTemplate(label, summary);
    }

    public record DailyTaskTemplate(String label, String summary) { }
}
