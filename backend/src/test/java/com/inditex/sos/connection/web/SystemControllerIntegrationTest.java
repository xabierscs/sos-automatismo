package com.inditex.sos.connection.web;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.inditex.sos.connection.application.ConnectionOrchestrator;
import com.inditex.sos.connection.application.ConnectionStatusRegistry;
import com.inditex.sos.connection.application.OperationInProgressException;
import com.inditex.sos.shared.web.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {SystemController.class, GlobalExceptionHandler.class})
class SystemControllerIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @MockitoBean private ConnectionOrchestrator orchestrator;
    @MockitoBean private ConnectionStatusRegistry registry;

    @Test
    void statusIsAvailableWithoutConnectionsAndContainsNoSecrets() throws Exception {
        when(registry.snapshot()).thenReturn(new ConnectionStatusRegistry().snapshot());
        mockMvc.perform(get("/api/system/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.services.length()").value(6))
                .andExpect(jsonPath("$.services[4].service").value("DATAGRAVITY"))
                .andExpect(jsonPath("$.services[5].service").value("AFTERSALES_SESSION"))
                .andExpect(jsonPath("$.services[5].message").value("Credenciales no configuradas"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void concurrentRestartReturnsConflict() throws Exception {
        doThrow(new OperationInProgressException()).when(orchestrator).restartAsync();
        mockMvc.perform(post("/api/system/connections/restart"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONNECTION_OPERATION_IN_PROGRESS"));
    }
}
