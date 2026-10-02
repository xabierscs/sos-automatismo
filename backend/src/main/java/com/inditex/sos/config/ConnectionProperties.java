package com.inditex.sos.config;

import com.inditex.sos.connection.domain.ServiceName;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("sos.connections")
public class ConnectionProperties {
    private boolean autoStart = true;
    private boolean interactiveSsoLogin = true;
    private String awsProfile = "";
    private String awsRegion = "eu-west-1";
    private String bastionId = "";
    private String ssmDocument = "AWS-StartPortForwardingSessionToRemoteHost";
    private Duration healthInterval = Duration.ofSeconds(10);
    private Duration connectTimeout = Duration.ofSeconds(3);
    private Duration startupGrace = Duration.ofSeconds(60);
    private List<TunnelDefinition> tunnels = new ArrayList<>();

    public boolean isAutoStart() { return autoStart; }
    public void setAutoStart(boolean autoStart) { this.autoStart = autoStart; }
    public boolean isInteractiveSsoLogin() { return interactiveSsoLogin; }
    public void setInteractiveSsoLogin(boolean interactiveSsoLogin) { this.interactiveSsoLogin = interactiveSsoLogin; }
    public String getAwsProfile() { return awsProfile; }
    public void setAwsProfile(String awsProfile) { this.awsProfile = awsProfile; }
    public String getAwsRegion() { return awsRegion; }
    public void setAwsRegion(String awsRegion) { this.awsRegion = awsRegion; }
    public String getBastionId() { return bastionId; }
    public void setBastionId(String bastionId) { this.bastionId = bastionId; }
    public String getSsmDocument() { return ssmDocument; }
    public void setSsmDocument(String ssmDocument) { this.ssmDocument = ssmDocument; }
    public Duration getHealthInterval() { return healthInterval; }
    public void setHealthInterval(Duration healthInterval) { this.healthInterval = healthInterval; }
    public Duration getConnectTimeout() { return connectTimeout; }
    public void setConnectTimeout(Duration connectTimeout) { this.connectTimeout = connectTimeout; }
    public Duration getStartupGrace() { return startupGrace; }
    public void setStartupGrace(Duration startupGrace) { this.startupGrace = startupGrace; }
    public List<TunnelDefinition> getTunnels() { return List.copyOf(tunnels); }
    public void setTunnels(List<TunnelDefinition> tunnels) { this.tunnels = new ArrayList<>(tunnels); }

    public static class TunnelDefinition {
        private String id = "";
        private ServiceName service;
        private String host = "";
        private int remotePort;
        private int localPort;
        private String secretName = "";
        private String database = "";
        private String healthPath = "";
        private String ecsCluster = "";
        private String ecsService = "";

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public ServiceName getService() { return service; }
        public void setService(ServiceName service) { this.service = service; }
        public String getHost() { return host; }
        public void setHost(String host) { this.host = host; }
        public int getRemotePort() { return remotePort; }
        public void setRemotePort(int remotePort) { this.remotePort = remotePort; }
        public int getLocalPort() { return localPort; }
        public void setLocalPort(int localPort) { this.localPort = localPort; }
        public String getSecretName() { return secretName; }
        public void setSecretName(String secretName) { this.secretName = secretName; }
        public String getDatabase() { return database; }
        public void setDatabase(String database) { this.database = database; }
        public String getHealthPath() { return healthPath; }
        public void setHealthPath(String healthPath) { this.healthPath = healthPath; }
        public String getEcsCluster() { return ecsCluster; }
        public void setEcsCluster(String ecsCluster) { this.ecsCluster = ecsCluster; }
        public String getEcsService() { return ecsService; }
        public void setEcsService(String ecsService) { this.ecsService = ecsService; }
        public boolean isDynamicHost() { return !ecsCluster.isBlank() && !ecsService.isBlank(); }
    }
}
