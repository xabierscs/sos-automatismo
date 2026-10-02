package com.inditex.sos.connection.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.inditex.sos.connection.domain.ConnectionState;
import com.inditex.sos.connection.domain.ServiceName;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ConnectionStatusRegistryTest {
    private final Instant now = Instant.parse("2026-09-29T12:00:00Z");
    private final ConnectionStatusRegistry registry =
            new ConnectionStatusRegistry(Clock.fixed(now, ZoneOffset.UTC));

    @Test
    void containsAllServicesAndMarksAftersalesUnconfigured() {
        assertThat(registry.snapshot()).hasSize(6);
        assertThat(registry.snapshot()).filteredOn(status -> status.service() == ServiceName.DATAGRAVITY)
                .singleElement().satisfies(status -> assertThat(status.message()).contains("Credenciales"));
        assertThat(registry.snapshot()).filteredOn(status -> status.service() == ServiceName.AFTERSALES_SESSION)
                .singleElement()
                .satisfies(status -> {
                    assertThat(status.state()).isEqualTo(ConnectionState.STOPPED);
                    assertThat(status.message()).contains("Credenciales");
                });
    }

    @Test
    void recordsFirstSuccessfulConnectionTime() {
        registry.update(ServiceName.AURORA, ConnectionState.CONNECTED, "ok", "127.0.0.1:3360");
        assertThat(registry.snapshot()).filteredOn(status -> status.service() == ServiceName.AURORA)
                .singleElement().satisfies(status -> {
                    assertThat(status.lastCheckedAt()).isEqualTo(now);
                    assertThat(status.lastConnectedAt()).isEqualTo(now);
                });
    }
}
