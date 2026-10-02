package com.inditex.sos.grids.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.inditex.sos.grids.application.GridTaskService;
import com.inditex.sos.grids.domain.GridMarket;
import com.inditex.sos.grids.domain.GridTaskSession;
import com.inditex.sos.grids.domain.GridTaskSession.Operation;
import com.inditex.sos.shared.web.GlobalExceptionHandler;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {GridTaskController.class, GlobalExceptionHandler.class})
class GridTaskControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean GridTaskService service;

    @Test
    void createsAndStartsCleanSession() throws Exception {
        GridTaskSession session = new GridTaskSession(Path.of("logs", "descuadre-grids", "10-00-00"));
        when(service.createSession()).thenReturn(session);
        when(service.start(eq(session.id()), eq(Operation.CLEAN), any())).thenAnswer(invocation -> {
            session.start(Operation.CLEAN, List.of(GridMarket.GB, GridMarket.US));
            return session;
        });

        mockMvc.perform(post("/api/descuadre-grids/sessions"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IDLE"));
        mockMvc.perform(post("/api/descuadre-grids/sessions/{id}/operations", session.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operation\":\"CLEAN\",\"markets\":[\"GB\",\"US\"]}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("RUNNING"))
                .andExpect(jsonPath("$.markets[1]").value("US"));
    }

    @Test
    void readsSessionLogs() throws Exception {
        UUID id = UUID.randomUUID();
        GridTaskSession session = new GridTaskSession(Path.of("logs", "descuadre-grids", "10-00-00"));
        session.addLog("INFO", "Sesion iniciada");
        when(service.find(id)).thenReturn(session);

        mockMvc.perform(get("/api/descuadre-grids/sessions/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logs[0].message").value("Sesion iniciada"));
    }

    @Test
    void readsGridCounts() throws Exception {
        when(service.counts()).thenReturn(new GridCountsResponse(3, 2, 1));
        when(service.activeNotIndexedCount()).thenReturn(3L);
        when(service.inactiveIndexedCount()).thenReturn(2L);
        when(service.groupsWithoutActiveProductsCount()).thenReturn(1L);

        mockMvc.perform(get("/api/descuadre-grids/sessions/counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeNotIndexed").value(3))
                .andExpect(jsonPath("$.groupsWithoutActiveProducts").value(1));
        mockMvc.perform(get("/api/descuadre-grids/sessions/counts/active-not-indexed"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").value(3));
        mockMvc.perform(get("/api/descuadre-grids/sessions/counts/inactive-indexed"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").value(2));
        mockMvc.perform(get("/api/descuadre-grids/sessions/counts/groups-without-active-products"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").value(1));
    }
}
