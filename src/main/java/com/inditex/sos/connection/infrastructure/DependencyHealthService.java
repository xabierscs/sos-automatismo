package com.inditex.sos.connection.infrastructure;

import com.inditex.sos.config.ConnectionProperties;
import com.inditex.sos.config.ConnectionProperties.TunnelDefinition;
import com.inditex.sos.connection.domain.ServiceName;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Base64;
import java.util.Optional;
import javax.net.ssl.HttpsURLConnection;
import org.springframework.stereotype.Component;

@Component
public class DependencyHealthService {
    private final ConnectionProperties properties;
    private final TunnelService tunnelService;
    private final SecretCredentialsProvider credentialsProvider;

    public DependencyHealthService(ConnectionProperties properties, TunnelService tunnelService,
            SecretCredentialsProvider credentialsProvider) {
        this.properties = properties;
        this.tunnelService = tunnelService;
        this.credentialsProvider = credentialsProvider;
    }

    public HealthResult check(ServiceName service) {
        if (!tunnelService.isPortOpen(service)) {
            return tunnelService.isStarting(service)
                    ? new HealthResult(false, true, "El tunel esta iniciando")
                    : new HealthResult(false, false, "El puerto local no esta disponible");
        }
        TunnelDefinition definition = tunnelService.definition(service).orElseThrow();
        return switch (service) {
            case AURORA -> checkAurora(definition);
            case OPENSEARCH -> checkOpenSearch(definition);
            case IMPORTER -> checkImporter();
            default -> new HealthResult(true, false, "Disponible");
        };
    }

    private HealthResult checkAurora(TunnelDefinition definition) {
        Optional<SecretCredentialsProvider.Credentials> credentials =
                credentialsProvider.find(definition.getSecretName());
        if (credentials.isEmpty() || definition.getDatabase().isBlank()) {
            return new HealthResult(true, false, "Puerto TCP disponible; SELECT 1 no configurado");
        }
        String jdbcUrl = "jdbc:mysql://127.0.0.1:" + definition.getLocalPort() + "/"
                + definition.getDatabase() + "?connectTimeout=" + properties.getConnectTimeout().toMillis()
                + "&socketTimeout=" + properties.getConnectTimeout().toMillis();
        try (Connection connection = DriverManager.getConnection(jdbcUrl,
                credentials.get().username(), credentials.get().password());
             Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(Math.max(1, Math.toIntExact(properties.getConnectTimeout().toSeconds())));
            statement.execute("SELECT 1");
            return new HealthResult(true, false, "SELECT 1 completado");
        } catch (Exception exception) {
            return new HealthResult(false, false, "Fallo en SELECT 1: " + safeMessage(exception));
        }
    }

    private HealthResult checkOpenSearch(TunnelDefinition definition) {
        Optional<SecretCredentialsProvider.Credentials> credentials =
                credentialsProvider.find(definition.getSecretName());
        if (credentials.isEmpty()) {
            return new HealthResult(true, false, "Puerto TCP disponible; autenticacion no configurada");
        }
        String path = definition.getHealthPath().isBlank() ? "/_cluster/health" : definition.getHealthPath();
        try {
            URL url = URI.create("https://127.0.0.1:" + definition.getLocalPort() + path).toURL();
            HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
            connection.setConnectTimeout(Math.toIntExact(properties.getConnectTimeout().toMillis()));
            connection.setReadTimeout(Math.toIntExact(properties.getConnectTimeout().toMillis()));
            // The TLS peer is reached through localhost, so its AWS hostname cannot match the URL.
            // Certificate-chain validation remains enabled through the JVM truststore.
            connection.setHostnameVerifier((ignored, session) -> true);
            String basic = credentials.get().username() + ":" + credentials.get().password();
            connection.setRequestProperty("Authorization", "Basic "
                    + Base64.getEncoder().encodeToString(basic.getBytes(StandardCharsets.UTF_8)));
            int code = connection.getResponseCode();
            connection.disconnect();
            return code >= 200 && code < 300
                    ? new HealthResult(true, false, "Cluster health disponible")
                    : new HealthResult(false, false, "OpenSearch respondio HTTP " + code);
        } catch (IOException exception) {
            return new HealthResult(false, false, "OpenSearch no responde: " + safeMessage(exception));
        }
    }

    private HealthResult checkImporter() {
        String discoveredIp = tunnelService.resolvedHost(ServiceName.IMPORTER);
        String message = discoveredIp.isBlank()
                ? "Tunel TCP disponible"
                : "Tunel TCP disponible - IP descubierta: " + discoveredIp;
        return new HealthResult(true, false, message);
    }

    private String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }

    public record HealthResult(boolean connected, boolean starting, String message) { }
}
