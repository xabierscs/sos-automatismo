package com.inditex.sos.grids.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.inditex.sos.grids.domain.GridMarket;
import com.inditex.sos.grids.domain.GridTaskSession;
import com.inditex.sos.grids.domain.GridTaskSession.Operation;
import com.inditex.sos.grids.infrastructure.GridImporterClient;
import com.inditex.sos.logs.infrastructure.OperationalLogRepository;
import com.inditex.sos.reports.infrastructure.AuroraConnectionFactory;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class GridTaskServiceTest {
    @Test
    void cleanKeepsLogsInMemoryWithoutUsingH2() throws Exception {
        OperationalLogRepository logs = mock(OperationalLogRepository.class);
        GridImporterClient importer = mock(GridImporterClient.class);
        when(importer.cleanProducts(GridMarket.GB.externalStoreId())).thenReturn("unexpected");
        GridTaskService service = service(importer, logs);
        GridTaskSession session = service.createSession();

        service.start(session.id(), Operation.CLEAN, List.of(GridMarket.GB));
        awaitTerminal(session);

        assertEquals(GridTaskSession.Status.COMPLETED, session.status());
        assertFalse(session.logs().isEmpty());
        verify(logs, never()).create(anyString(), anyString(), anyString(), anyString(), anyString(), anyString(),
                anyList(), any(Instant.class));
        verify(logs, never()).append(anyString(), anyLong(), any(Instant.class), anyString(), anyString(),
                any(), anyList());
        service.close();
    }

    @Test
    void cuadreContinuesWhenLogEntryPersistenceFails() throws Exception {
        OperationalLogRepository logs = mock(OperationalLogRepository.class);
        doThrow(new IllegalStateException("insert failed")).when(logs).append(
                anyString(), anyLong(), any(Instant.class), anyString(), anyString(), any(), anyList());
        AuroraConnectionFactory connections = emptyQueries();
        GridTaskService service = new GridTaskService(connections, mock(GridImporterClient.class), logs);
        GridTaskSession session = service.createSession();

        service.start(session.id(), Operation.CUADRE, List.of());
        awaitTerminal(session);

        assertEquals(GridTaskSession.Status.COMPLETED, session.status());
        verify(logs).append(anyString(), anyLong(), any(Instant.class), anyString(), anyString(), any(), anyList());
        service.close();
    }

    private static GridTaskService service(OperationalLogRepository logs) {
        return service(mock(GridImporterClient.class), logs);
    }

    private static GridTaskService service(GridImporterClient importer, OperationalLogRepository logs) {
        return new GridTaskService(mock(AuroraConnectionFactory.class), importer, logs);
    }

    private static AuroraConnectionFactory emptyQueries() throws Exception {
        AuroraConnectionFactory connections = mock(AuroraConnectionFactory.class);
        Connection connection = mock(Connection.class);
        Statement statement = mock(Statement.class);
        ResultSet result = mock(ResultSet.class);
        when(connections.open()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(anyString())).thenReturn(result);
        when(result.next()).thenReturn(false);
        return connections;
    }

    private static void awaitTerminal(GridTaskSession session) throws InterruptedException {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
        while (session.status() == GridTaskSession.Status.RUNNING && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
    }
}
