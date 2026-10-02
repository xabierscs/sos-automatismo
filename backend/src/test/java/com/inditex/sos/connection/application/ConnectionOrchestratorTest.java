package com.inditex.sos.connection.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

import com.inditex.sos.aftersales.AftersalesSessionService;
import com.inditex.sos.config.ConnectionProperties;
import com.inditex.sos.config.CuadreTecProperties;
import com.inditex.sos.connection.infrastructure.AwsSsoService;
import com.inditex.sos.connection.infrastructure.DependencyHealthService;
import com.inditex.sos.connection.infrastructure.TunnelService;
import com.inditex.sos.cuadretec.infrastructure.CuadreTecCredentialsProvider;
import com.inditex.sos.cuadretec.infrastructure.DataGravityClient;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.Optional;
import com.inditex.sos.connection.domain.ConnectionState;
import com.inditex.sos.connection.domain.ServiceName;
import org.junit.jupiter.api.Test;

class ConnectionOrchestratorTest {
    @Test
    void rejectsASecondLifecycleOperationWhileTheFirstIsRunning() throws Exception {
        ConnectionProperties properties = new ConnectionProperties();
        AwsSsoService sso = mock(AwsSsoService.class);
        TunnelService tunnels = mock(TunnelService.class);
        DependencyHealthService health = mock(DependencyHealthService.class);
        AftersalesSessionService aftersales = mock(AftersalesSessionService.class);
        CuadreTecCredentialsProvider credentials = mock(CuadreTecCredentialsProvider.class);
        DataGravityClient dataGravity = mock(DataGravityClient.class);
        CountDownLatch enteredSso = new CountDownLatch(1);
        CountDownLatch releaseSso = new CountDownLatch(1);
        doAnswer(invocation -> {
            enteredSso.countDown();
            releaseSso.await(5, TimeUnit.SECONDS);
            return null;
        }).when(sso).ensureSession();

        ConnectionOrchestrator orchestrator = new ConnectionOrchestrator(properties,
                new ConnectionStatusRegistry(), sso, tunnels, health, aftersales,
                new CuadreTecProperties(), credentials, dataGravity);
        try {
            orchestrator.restartAsync();
            enteredSso.await(2, TimeUnit.SECONDS);
            assertThatThrownBy(orchestrator::stopAsync)
                    .isInstanceOf(OperationInProgressException.class);
        } finally {
            releaseSso.countDown();
            orchestrator.shutdown();
        }
    }

    @Test
    void leavesDataGravityStoppedWhenCredentialsAreMissing() throws Exception {
        Fixture fixture = fixture(false, 0);
        try {
            fixture.orchestrator.restartAsync();
            awaitIdle(fixture.orchestrator);
            assertThat(fixture.registry.snapshot()).filteredOn(status -> status.service() == ServiceName.DATAGRAVITY)
                    .singleElement().satisfies(status -> {
                        assertThat(status.state()).isEqualTo(ConnectionState.STOPPED);
                        assertThat(status.message()).isEqualTo("Credenciales no configuradas");
                    });
        } finally { fixture.orchestrator.shutdown(); }
    }

    @Test
    void connectsDataGravityAndStopDeactivatesIt() throws Exception {
        Fixture fixture = fixture(true, 12_804);
        try {
            fixture.orchestrator.restartAsync();
            awaitIdle(fixture.orchestrator);
            assertThat(fixture.registry.snapshot()).filteredOn(status -> status.service() == ServiceName.DATAGRAVITY)
                    .singleElement().satisfies(status -> {
                        assertThat(status.state()).isEqualTo(ConnectionState.CONNECTED);
                        assertThat(status.message()).isEqualTo("Disponible, 12804 registros");
                    });
            fixture.orchestrator.stopAsync();
            awaitIdle(fixture.orchestrator);
            verify(fixture.dataGravity, org.mockito.Mockito.atLeastOnce()).deactivate();
            assertThat(fixture.registry.snapshot()).filteredOn(status -> status.service() == ServiceName.DATAGRAVITY)
                    .singleElement().satisfies(status -> assertThat(status.state()).isEqualTo(ConnectionState.STOPPED));
        } finally { fixture.orchestrator.shutdown(); }
    }

    private Fixture fixture(boolean hasCredentials, long count) {
        ConnectionProperties properties = new ConnectionProperties();
        properties.setHealthInterval(java.time.Duration.ofHours(1));
        AwsSsoService sso = mock(AwsSsoService.class);
        TunnelService tunnels = mock(TunnelService.class);
        when(tunnels.definition(any())).thenReturn(Optional.empty());
        DependencyHealthService health = mock(DependencyHealthService.class);
        AftersalesSessionService aftersales = mock(AftersalesSessionService.class);
        CuadreTecCredentialsProvider credentials = mock(CuadreTecCredentialsProvider.class);
        when(credentials.hasCredentials()).thenReturn(hasCredentials);
        DataGravityClient dataGravity = mock(DataGravityClient.class);
        AtomicBoolean active = new AtomicBoolean();
        doAnswer(invocation -> { active.set(true); return null; }).when(dataGravity).activate();
        doAnswer(invocation -> { active.set(false); return null; }).when(dataGravity).deactivate();
        when(dataGravity.isActive()).thenAnswer(invocation -> active.get());
        when(dataGravity.healthCount()).thenReturn(count);
        CuadreTecProperties dataGravityProperties = new CuadreTecProperties();
        dataGravityProperties.setHealthInterval(java.time.Duration.ofHours(1));
        ConnectionStatusRegistry registry = new ConnectionStatusRegistry();
        return new Fixture(new ConnectionOrchestrator(properties, registry, sso, tunnels, health, aftersales,
                dataGravityProperties, credentials, dataGravity), registry, dataGravity);
    }

    private static void awaitIdle(ConnectionOrchestrator orchestrator) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        do { Thread.sleep(10); } while (orchestrator.isOperationInProgress() && System.nanoTime() < deadline);
        assertThat(orchestrator.isOperationInProgress()).isFalse();
    }

    private record Fixture(ConnectionOrchestrator orchestrator, ConnectionStatusRegistry registry,
            DataGravityClient dataGravity) {}
}
