package com.inditex.sos.connection.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.inditex.sos.config.ConnectionProperties;
import com.inditex.sos.config.ConnectionProperties.TunnelDefinition;
import com.inditex.sos.connection.domain.ServiceName;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DependencyHealthServiceTest {
    @Mock private TunnelService tunnelService;
    @Mock private SecretCredentialsProvider credentialsProvider;
    @Test
    void importerHealthUsesTheReachableTunnelWithoutCallingAnUnknownEndpoint() {
        TunnelDefinition definition = new TunnelDefinition();
        definition.setService(ServiceName.IMPORTER);
        definition.setLocalPort(8081);
        when(tunnelService.isPortOpen(ServiceName.IMPORTER)).thenReturn(true);
        when(tunnelService.definition(ServiceName.IMPORTER)).thenReturn(Optional.of(definition));
        when(tunnelService.resolvedHost(ServiceName.IMPORTER)).thenReturn("10.255.56.161");

        DependencyHealthService service = new DependencyHealthService(
                new ConnectionProperties(), tunnelService, credentialsProvider);
        DependencyHealthService.HealthResult result = service.check(ServiceName.IMPORTER);
        assertThat(result.connected()).isTrue();
        assertThat(result.message()).isEqualTo(
                "Tunel TCP disponible - IP descubierta: 10.255.56.161");
    }
}
