package com.inditex.sos.logs.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.inditex.sos.logs.application.OperationalLogArchiveService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OperationalLogController.class)
class OperationalLogControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean OperationalLogArchiveService service;

    @Test
    void listsLogsFromDifferentTasks() throws Exception {
        when(service.findAll()).thenReturn(List.of(new OperationalLogFileResponse(
                "descuadre-grids/20260930/10-00/log.jsonl", "descuadre-grids", "20260930",
                "10-00", "log.jsonl", "CUADRE", List.of(), List.of())));

        mockMvc.perform(get("/api/logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].task").value("descuadre-grids"));
    }
}
