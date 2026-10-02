package com.inditex.sos.donations;

import com.inditex.sos.aftersales.WindowsCredentialManager;
import org.springframework.stereotype.Component;

@Component
public class DonateCredentialsProvider {
    static final String RETOOL_TARGET = "SOS-Automatismo-Retool-Repair-Donate";
    static final String CANCEL_TARGET = "SOS-Automatismo-Cancellation-Donate";
    static final String CREDIT_TARGET = "SOS-Automatismo-Get-Credit-Donate";
    private final WindowsCredentialManager credentials;

    public DonateCredentialsProvider(WindowsCredentialManager credentials) { this.credentials = credentials; }

    public DonateCredentials get() {
        return new DonateCredentials(read(RETOOL_TARGET, "retool/repair-donate"),
                read(CANCEL_TARGET, "cancellation_donate"), read(CREDIT_TARGET, "get_credit_donate"));
    }

    private String read(String target, String category) {
        return credentials.read(target).map(WindowsCredentialManager.Credential::password)
                .filter(value -> !value.isBlank()).map(String::strip)
                .orElseThrow(() -> new IllegalStateException(
                        "Falta la credencial " + category + ". Ejecuta configure-credentials.bat"));
    }

    public record DonateCredentials(String retoolApiKey, String cancellationAuthorization,
                                    String creditAuthorization) {
        @Override public String toString() { return "DonateCredentials[retoolApiKey=***, cancellationAuthorization=***, creditAuthorization=***]"; }
    }
}
