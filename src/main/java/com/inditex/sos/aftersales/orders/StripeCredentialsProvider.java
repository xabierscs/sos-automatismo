package com.inditex.sos.aftersales.orders;

import com.inditex.sos.aftersales.WindowsCredentialManager;
import com.inditex.sos.config.StripeProperties;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
class StripeCredentialsProvider {
    private static final Map<Integer, Market> MARKETS = Map.of(
            10701, new Market("EK", "SOS-Automatismo-Stripe-EK"),
            10703, new Market("EJ", "SOS-Automatismo-Stripe-EJ"),
            11708, new Market("EL", "SOS-Automatismo-Stripe-EL"),
            11719, new Market("US", "SOS-Automatismo-Stripe-US"),
            10706, new Market("UK", "SOS-Automatismo-Stripe-UK"));
    private final StripeProperties properties;
    private final WindowsCredentialManager credentialManager;

    StripeCredentialsProvider(StripeProperties properties, WindowsCredentialManager credentialManager) {
        this.properties = properties;
        this.credentialManager = credentialManager;
    }

    StripeCredential get(int storeId) {
        Market market = MARKETS.get(storeId);
        if (market == null) throw new IllegalArgumentException("No existe cuenta Stripe para el store " + storeId);
        String configured = configuredToken(market.code());
        String token = configured == null || configured.isBlank()
                ? credentialManager.read(market.target()).map(WindowsCredentialManager.Credential::password).orElse(null)
                : configured;
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("Falta la credencial Stripe " + market.code());
        }
        return new StripeCredential(market.code(), token.trim());
    }

    private String configuredToken(String market) {
        return switch (market) {
            case "EK" -> properties.getEkToken();
            case "EJ" -> properties.getEjToken();
            case "EL" -> properties.getElToken();
            case "US" -> properties.getUsToken();
            case "UK" -> properties.getUkToken();
            default -> "";
        };
    }

    record StripeCredential(String market, String token) { }
    private record Market(String code, String target) { }
}
