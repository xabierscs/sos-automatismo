package com.inditex.sos.connection.application;

import com.inditex.sos.connection.domain.ConnectionState;
import com.inditex.sos.connection.domain.ConnectionStatus;
import com.inditex.sos.connection.domain.ServiceName;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.springframework.stereotype.Component;

@Component
public class ConnectionStatusRegistry {
    private final Map<ServiceName, ConnectionStatus> statuses = new EnumMap<>(ServiceName.class);
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final Clock clock;

    public ConnectionStatusRegistry() {
        this(Clock.systemUTC());
    }

    ConnectionStatusRegistry(Clock clock) {
        this.clock = clock;
        Arrays.stream(ServiceName.values()).forEach(service -> statuses.put(service,
                new ConnectionStatus(service, ConnectionState.STOPPED,
                        service == ServiceName.AFTERSALES_SESSION || service == ServiceName.DATAGRAVITY
                                ? "Credenciales no configuradas" : "Detenido",
                        "", Instant.now(clock), null)));
    }

    public void update(ServiceName service, ConnectionState state, String message, String endpoint) {
        lock.writeLock().lock();
        try {
            ConnectionStatus previous = statuses.get(service);
            Instant now = Instant.now(clock);
            Instant connectedAt = state == ConnectionState.CONNECTED
                    ? (previous.state() == ConnectionState.CONNECTED ? previous.lastConnectedAt() : now)
                    : previous.lastConnectedAt();
            statuses.put(service, new ConnectionStatus(service, state, message, endpoint, now, connectedAt));
        } finally {
            lock.writeLock().unlock();
        }
    }

    public List<ConnectionStatus> snapshot() {
        lock.readLock().lock();
        try {
            return statuses.values().stream()
                    .sorted(Comparator.comparingInt(status -> status.service().ordinal()))
                    .toList();
        } finally {
            lock.readLock().unlock();
        }
    }
}
