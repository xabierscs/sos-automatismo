package com.inditex.sos.connection.infrastructure;

import com.inditex.sos.config.ConnectionProperties;
import com.inditex.sos.config.ConnectionProperties.TunnelDefinition;
import com.inditex.sos.connection.domain.ServiceName;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class TunnelService {
    private final ConnectionProperties properties;
    private final ImporterDiscovery importerDiscovery;
    private final Map<ServiceName, ManagedTunnel> tunnels = new EnumMap<>(ServiceName.class);

    public TunnelService(ConnectionProperties properties, ImporterDiscovery importerDiscovery) {
        this.properties = properties;
        this.importerDiscovery = importerDiscovery;
        properties.getTunnels().forEach(definition -> {
            if (definition.getService() != null) {
                tunnels.put(definition.getService(), new ManagedTunnel(definition));
            }
        });
    }

    public void start(ServiceName service) {
        validateConfiguration();
        ManagedTunnel tunnel = Optional.ofNullable(tunnels.get(service))
                .orElseThrow(() -> new TunnelConfigurationException("No hay tunel configurado para " + service));
        TunnelDefinition definition = tunnel.definition();
        String host = definition.isDynamicHost()
                ? importerDiscovery.findPrivateIp(definition.getEcsCluster(), definition.getEcsService())
                : definition.getHost();
        if (host.isBlank()) {
            throw new TunnelConfigurationException("Falta el host del tunel " + definition.getId());
        }
        tunnel.start(properties.getAwsProfile(), properties.getBastionId(), properties.getSsmDocument(), host);
    }

    public void stopAll() {
        tunnels.values().forEach(ManagedTunnel::stop);
    }

    public Optional<TunnelDefinition> definition(ServiceName service) {
        return Optional.ofNullable(tunnels.get(service)).map(ManagedTunnel::definition);
    }

    public boolean isPortOpen(ServiceName service) {
        ManagedTunnel tunnel = tunnels.get(service);
        return tunnel != null && tunnel.isPortOpen(properties.getConnectTimeout());
    }

    public boolean isStarting(ServiceName service) {
        ManagedTunnel tunnel = tunnels.get(service);
        return tunnel != null && tunnel.isProcessAlive() && tunnel.withinGrace(properties.getStartupGrace());
    }

    public String endpoint(ServiceName service) {
        return definition(service).map(value -> "127.0.0.1:" + value.getLocalPort()).orElse("");
    }

    public String resolvedHost(ServiceName service) {
        ManagedTunnel tunnel = tunnels.get(service);
        return tunnel == null ? "" : tunnel.resolvedHost();
    }

    private void validateConfiguration() {
        if (!tunnels.isEmpty() && properties.getBastionId().isBlank()) {
            throw new TunnelConfigurationException("Falta configurar sos.connections.bastion-id");
        }
    }

    public static class TunnelConfigurationException extends RuntimeException {
        public TunnelConfigurationException(String message) { super(message); }
    }
}
