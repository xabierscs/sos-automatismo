package com.inditex.sos.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("sos.aftersales")
public class AftersalesProperties {
    private boolean enabled = true;
    private String baseUrl = "https://resaftsrva-orders-za.axinocp1.central.inditex.grp";
    private String openAmUrl = "https://auth.inditex.com/openam";
    private String realm = "itxid";
    private String loginPath = "/resaftsrva/api/auth/login?return_to=%2Fweb%2Fadmin";
    private String validationPath = "/resaftsrva/web/admin";
    private String openAmCookieName = "itxtoken";
    private String sessionCookieName = "session";
    private String username = "";
    private String password = "";
    private boolean allowInsecureTls;
    private Duration sessionTtl = Duration.ofMinutes(45);
    private Duration requestTimeout = Duration.ofSeconds(15);
    private Duration reviveStepDelay = Duration.ofSeconds(2);

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getOpenAmUrl() { return openAmUrl; }
    public void setOpenAmUrl(String openAmUrl) { this.openAmUrl = openAmUrl; }
    public String getRealm() { return realm; }
    public void setRealm(String realm) { this.realm = realm; }
    public String getLoginPath() { return loginPath; }
    public void setLoginPath(String loginPath) { this.loginPath = loginPath; }
    public String getValidationPath() { return validationPath; }
    public void setValidationPath(String validationPath) { this.validationPath = validationPath; }
    public String getOpenAmCookieName() { return openAmCookieName; }
    public void setOpenAmCookieName(String openAmCookieName) { this.openAmCookieName = openAmCookieName; }
    public String getSessionCookieName() { return sessionCookieName; }
    public void setSessionCookieName(String sessionCookieName) { this.sessionCookieName = sessionCookieName; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public boolean isAllowInsecureTls() { return allowInsecureTls; }
    public void setAllowInsecureTls(boolean allowInsecureTls) { this.allowInsecureTls = allowInsecureTls; }
    public Duration getSessionTtl() { return sessionTtl; }
    public void setSessionTtl(Duration sessionTtl) { this.sessionTtl = sessionTtl; }
    public Duration getRequestTimeout() { return requestTimeout; }
    public void setRequestTimeout(Duration requestTimeout) { this.requestTimeout = requestTimeout; }
    public Duration getReviveStepDelay() { return reviveStepDelay; }
    public void setReviveStepDelay(Duration reviveStepDelay) { this.reviveStepDelay = reviveStepDelay; }

    public boolean hasCredentials() {
        return username != null && !username.isBlank() && password != null && !password.isBlank();
    }
}
