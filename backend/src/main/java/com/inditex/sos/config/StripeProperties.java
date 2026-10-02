package com.inditex.sos.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("sos.stripe")
public class StripeProperties {
    private String baseUrl = "https://api.stripe.com";
    private String ekToken = "";
    private String ejToken = "";
    private String elToken = "";
    private String usToken = "";
    private String ukToken = "";
    private Duration requestTimeout = Duration.ofSeconds(20);

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getEkToken() { return ekToken; }
    public void setEkToken(String ekToken) { this.ekToken = ekToken; }
    public String getEjToken() { return ejToken; }
    public void setEjToken(String ejToken) { this.ejToken = ejToken; }
    public String getElToken() { return elToken; }
    public void setElToken(String elToken) { this.elToken = elToken; }
    public String getUsToken() { return usToken; }
    public void setUsToken(String usToken) { this.usToken = usToken; }
    public String getUkToken() { return ukToken; }
    public void setUkToken(String ukToken) { this.ukToken = ukToken; }
    public Duration getRequestTimeout() { return requestTimeout; }
    public void setRequestTimeout(Duration requestTimeout) { this.requestTimeout = requestTimeout; }
}
