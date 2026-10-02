package com.inditex.sos.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("sos.donate-cancellation")
public class DonateCancellationProperties {
    private String retoolUrl;
    private String cancelUrl;
    private String creditUrl;
    private String databasePath = "result/cancelar-donaciones/cancelar-donaciones";
    private Duration requestTimeout = Duration.ofSeconds(30);
    private Duration pollInterval = Duration.ofSeconds(2);

    public String getRetoolUrl() { return retoolUrl; }
    public void setRetoolUrl(String retoolUrl) { this.retoolUrl = retoolUrl; }
    public String getCancelUrl() { return cancelUrl; }
    public void setCancelUrl(String cancelUrl) { this.cancelUrl = cancelUrl; }
    public String getCreditUrl() { return creditUrl; }
    public void setCreditUrl(String creditUrl) { this.creditUrl = creditUrl; }
    public String getDatabasePath() { return databasePath; }
    public void setDatabasePath(String databasePath) { this.databasePath = databasePath; }
    public Duration getRequestTimeout() { return requestTimeout; }
    public void setRequestTimeout(Duration requestTimeout) { this.requestTimeout = requestTimeout; }
    public Duration getPollInterval() { return pollInterval; }
    public void setPollInterval(Duration pollInterval) { this.pollInterval = pollInterval; }
}
