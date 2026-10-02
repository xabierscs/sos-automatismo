package com.inditex.sos.reports.infrastructure;

import com.inditex.sos.config.ConnectionProperties;
import com.inditex.sos.config.ConnectionProperties.TunnelDefinition;
import com.inditex.sos.connection.domain.ServiceName;
import com.inditex.sos.connection.infrastructure.SecretCredentialsProvider;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.springframework.stereotype.Component;

@Component
public class AuroraConnectionFactory {
    private final ConnectionProperties properties;
    private final SecretCredentialsProvider credentialsProvider;

    public AuroraConnectionFactory(ConnectionProperties properties, SecretCredentialsProvider credentialsProvider) {
        this.properties = properties;
        this.credentialsProvider = credentialsProvider;
    }

    public Connection open() throws SQLException {
        TunnelDefinition definition = properties.getTunnels().stream()
                .filter(tunnel -> tunnel.getService() == ServiceName.AURORA).findFirst()
                .orElseThrow(() -> new ReportDatabaseException("El túnel Aurora no está configurado"));
        SecretCredentialsProvider.Credentials credentials = credentialsProvider.find(definition.getSecretName())
                .orElseThrow(() -> new ReportDatabaseException("Las credenciales Aurora no están configuradas"));
        String database = definition.getDatabase().isBlank() ? "SALESMANAGER" : definition.getDatabase();
        String url = "jdbc:mysql://127.0.0.1:" + definition.getLocalPort() + "/" + database
                + "?useCursorFetch=true&useServerPrepStmts=false&connectTimeout="
                + properties.getConnectTimeout().toMillis();
        return DriverManager.getConnection(url, credentials.username(), credentials.password());
    }

    public static class ReportDatabaseException extends RuntimeException {
        public ReportDatabaseException(String message) { super(message); }
        public ReportDatabaseException(String message, Throwable cause) { super(message, cause); }
    }
}
