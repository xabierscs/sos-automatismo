package com.inditex.sos.aftersales;

import com.inditex.sos.config.AftersalesProperties;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class AftersalesCredentialsProvider {
    private final AftersalesProperties properties;
    private final WindowsCredentialManager credentialManager;

    public AftersalesCredentialsProvider(
            AftersalesProperties properties, WindowsCredentialManager credentialManager) {
        this.properties = properties;
        this.credentialManager = credentialManager;
    }

    public Optional<Credentials> find() {
        if (properties.hasCredentials()) {
            return Optional.of(new Credentials(properties.getUsername(), properties.getPassword()));
        }
        return credentialManager.read()
                .map(value -> new Credentials(value.username(), value.password()));
    }

    public record Credentials(String username, String password) {
        @Override public String toString() {
            return "Credentials[username=" + username + ", password=***]";
        }
    }
}
