package com.inditex.sos.cuadretec.infrastructure;

import com.inditex.sos.aftersales.WindowsCredentialManager;
import com.inditex.sos.config.CuadreTecProperties;
import org.springframework.stereotype.Component;
import java.util.Optional;

@Component
public class CuadreTecCredentialsProvider {
    public static final String CLIENT_ID_TARGET = "SOS-Automatismo-CuadreTEC-ClientId";
    public static final String CLIENT_SECRET_TARGET = "SOS-Automatismo-CuadreTEC-ClientSecret";
    public static final String RESOURCE_TARGET = "SOS-Automatismo-CuadreTEC-Resource";
    private final CuadreTecProperties properties;
    private final WindowsCredentialManager manager;

    public CuadreTecCredentialsProvider(CuadreTecProperties properties, WindowsCredentialManager manager) {
        this.properties = properties;
        this.manager = manager;
    }

    public Credentials get() {
        return find().orElseThrow(() -> new IllegalStateException(
                "Faltan credenciales de DataGravity. Ejecute configure-credentials.bat"));
    }

    public boolean hasCredentials() { return find().isPresent(); }

    public Optional<Credentials> find() {
        String clientId = first(true, System.getenv("CUADRE_TEC_CLIENT_ID"), properties.getClientId(), read(CLIENT_ID_TARGET));
        String secret = first(false, System.getenv("CUADRE_TEC_CLIENT_SECRET"), properties.getClientSecret(), read(CLIENT_SECRET_TARGET));
        String resource = first(true, System.getenv("CUADRE_TEC_RESOURCE"), properties.getResource(), read(RESOURCE_TARGET));
        return clientId.isBlank() || secret.isBlank() || resource.isBlank()
                ? Optional.empty() : Optional.of(new Credentials(clientId, secret, resource));
    }

    private String read(String target) { return manager.read(target).map(WindowsCredentialManager.Credential::password).orElse(""); }
    private static String first(boolean trim, String... values) {
        for (String value : values) if (value != null && !value.isBlank()) return trim ? value.trim() : value;
        return "";
    }

    public record Credentials(String clientId, String clientSecret, String resource) {
        @Override public String toString() { return "Credentials[clientId=***, clientSecret=***, resource=***]"; }
    }
}
