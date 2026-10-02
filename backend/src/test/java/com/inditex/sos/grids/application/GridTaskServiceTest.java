package com.inditex.sos.grids.application;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import com.inditex.sos.grids.domain.GridMarket;
import com.inditex.sos.grids.domain.GridTaskSession;
import com.inditex.sos.grids.domain.GridTaskSession.Operation;
import com.inditex.sos.grids.infrastructure.GridImporterClient;
import com.inditex.sos.logs.infrastructure.OperationalLogRepository;
import com.inditex.sos.reports.infrastructure.AuroraConnectionFactory;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class GridTaskServiceTest {
    @Test
    void releasesOperationLockWhenLogCreationFails() {
        OperationalLogRepository logs = mock(OperationalLogRepository.class);
        doThrow(new IllegalStateException("insert failed")).when(logs).create(
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyList(), any(Instant.class));
        GridTaskService service = service(logs);
        GridTaskSession session = service.createSession();

        assertThrows(IllegalStateException.class,
                () -> service.start(session.id(), Operation.CLEAN, List.of(GridMarket.GB)));
        assertEquals(GridTaskSession.Status.FAILED, session.status());
        assertThrows(IllegalArgumentException.class,
                () -> service.start(session.id(), Operation.CLEAN, List.of()));

        service.close();
    }

    @Test
    void createsUniqueLogIdsForRapidRetries() {
        OperationalLogRepository logs = mock(OperationalLogRepository.class);
        doThrow(new IllegalStateException("insert failed")).when(logs).create(
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyList(), any(Instant.class));
        GridTaskService service = service(logs);
        GridTaskSession session = service.createSession();

        assertThrows(IllegalStateException.class,
                () -> service.start(session.id(), Operation.CLEAN, List.of(GridMarket.GB)));
        assertThrows(IllegalStateException.class,
                () -> service.start(session.id(), Operation.CLEAN, List.of(GridMarket.GB)));

        ArgumentCaptor<String> ids = ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(logs, org.mockito.Mockito.times(2)).create(ids.capture(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyList(), any(Instant.class));
        assertNotEquals(ids.getAllValues().get(0), ids.getAllValues().get(1));
        service.close();
    }

    private static GridTaskService service(OperationalLogRepository logs) {
        return new GridTaskService(mock(AuroraConnectionFactory.class), mock(GridImporterClient.class), logs);
    }
}
