package com.inditex.sos.connection.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.config.ConnectionProperties;
import java.util.Optional;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueRequest;

@Component
public class SecretCredentialsProvider {
    private final ConnectionProperties properties;
    private final ObjectMapper objectMapper;

    public SecretCredentialsProvider(ConnectionProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public Optional<Credentials> find(String secretName) {
        if (secretName == null || secretName.isBlank()) {
            return Optional.empty();
        }
        try (SecretsManagerClient client = SecretsManagerClient.builder()
                .region(Region.of(properties.getAwsRegion()))
                .credentialsProvider(ProfileCredentialsProvider.create(properties.getAwsProfile()))
                .build()) {
            String value = client.getSecretValue(
                    GetSecretValueRequest.builder().secretId(secretName).build()).secretString();
            JsonNode json = objectMapper.readTree(value);
            String username = firstText(json, "db_user", "os_user", "username", "user");
            String password = firstText(json, "db_password", "os_password", "password", "pass");
            if (username == null || password == null) {
                throw new SecretException("El secreto configurado no contiene usuario y contrasena");
            }
            return Optional.of(new Credentials(username, password));
        } catch (JsonProcessingException exception) {
            throw new SecretException("El secreto configurado no contiene JSON valido", exception);
        } catch (RuntimeException exception) {
            if (exception instanceof SecretException secretException) {
                throw secretException;
            }
            throw new SecretException("No se pudieron obtener las credenciales configuradas", exception);
        }
    }

    private String firstText(JsonNode json, String... names) {
        for (String name : names) {
            JsonNode value = json.get(name);
            if (value != null && value.isTextual() && !value.textValue().isBlank()) {
                return value.textValue();
            }
        }
        return null;
    }

    public record Credentials(String username, String password) { }

    public static class SecretException extends RuntimeException {
        public SecretException(String message) { super(message); }
        public SecretException(String message, Throwable cause) { super(message, cause); }
    }
}
