package com.inditex.sos.connection.infrastructure;

import com.inditex.sos.config.ConnectionProperties;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sts.StsClient;

@Component
public class AwsSsoService {
    private static final Logger LOGGER = LoggerFactory.getLogger(AwsSsoService.class);
    private final ConnectionProperties properties;

    public AwsSsoService(ConnectionProperties properties) {
        this.properties = properties;
    }

    public void ensureSession() {
        validateConfiguration();
        if (isSessionValid()) {
            return;
        }
        if (!properties.isInteractiveSsoLogin()) {
            throw new SsoUnavailableException("La sesion AWS SSO no es valida y el login interactivo esta desactivado");
        }
        interactiveLogin();
        if (!isSessionValid()) {
            throw new SsoUnavailableException("No se pudo validar AWS SSO despues del login");
        }
    }

    public boolean isSessionValid() {
        if (properties.getAwsProfile().isBlank()) {
            return false;
        }
        try (StsClient sts = StsClient.builder()
                .region(Region.of(properties.getAwsRegion()))
                .credentialsProvider(ProfileCredentialsProvider.create(properties.getAwsProfile()))
                .overrideConfiguration(ClientOverrideConfiguration.builder()
                        .apiCallTimeout(Duration.ofSeconds(10))
                        .apiCallAttemptTimeout(Duration.ofSeconds(5))
                        .build())
                .build()) {
            return sts.getCallerIdentity().account() != null;
        } catch (RuntimeException exception) {
            LOGGER.debug("AWS SSO no disponible: {}", exception.getMessage());
            return false;
        }
    }

    private void validateConfiguration() {
        if (properties.getAwsProfile().isBlank()) {
            throw new SsoUnavailableException("Falta configurar sos.connections.aws-profile");
        }
    }

    private void interactiveLogin() {
        Process process = null;
        try {
            process = new ProcessBuilder("aws", "sso", "login", "--profile", properties.getAwsProfile())
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    LOGGER.info("AWS SSO: {}", line);
                }
            }
            if (!process.waitFor(5, TimeUnit.MINUTES) || process.exitValue() != 0) {
                throw new SsoUnavailableException("El comando aws sso login no termino correctamente");
            }
        } catch (IOException exception) {
            throw new SsoUnavailableException("No se pudo ejecutar AWS CLI", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new SsoUnavailableException("Login AWS SSO interrumpido", exception);
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    public static class SsoUnavailableException extends RuntimeException {
        public SsoUnavailableException(String message) { super(message); }
        public SsoUnavailableException(String message, Throwable cause) { super(message, cause); }
    }
}
