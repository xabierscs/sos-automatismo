package com.inditex.sos.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("sos.donate-cancellation")
public class DonateCancellationProperties {
    private String retoolUrl;
    private String cancelUrl;
    private String creditUrl;
    private Duration requestTimeout = Duration.ofSeconds(30);
    private Duration pollInterval = Duration.ofSeconds(2);

    public String getRetoolUrl() { return retoolUrl; }
    public void setRetoolUrl(String retoolUrl) { this.retoolUrl = retoolUrl; }
    public String getCancelUrl() { return cancelUrl; }
    public void setCancelUrl(String cancelUrl) { this.cancelUrl = cancelUrl; }
    public String getCreditUrl() { return creditUrl; }
    public void setCreditUrl(String creditUrl) { this.creditUrl = creditUrl; }
    public Duration getRequestTimeout() { return requestTimeout; }
    public void setRequestTimeout(Duration requestTimeout) { this.requestTimeout = requestTimeout; }
    public Duration getPollInterval() { return pollInterval; }
    public void setPollInterval(Duration pollInterval) { this.pollInterval = pollInterval; }
}
