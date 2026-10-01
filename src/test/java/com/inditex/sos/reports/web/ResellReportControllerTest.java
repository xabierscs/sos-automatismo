package com.inditex.sos.reports.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.inditex.sos.reports.application.ReportExecutionService;
import com.inditex.sos.reports.domain.ReportExecution;
import com.inditex.sos.reports.domain.ReportType;
import com.inditex.sos.shared.web.GlobalExceptionHandler;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {ResellReportController.class, GlobalExceptionHandler.class})
class ResellReportControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean ReportExecutionService service;

    @Test
    void startsAndReadsExecutionProgress() throws Exception {
        ReportExecution execution = new ReportExecution(ReportType.PRODUCTOS);
        execution.running("QUERYING", "Ejecutando SELECT", 20);
        when(service.start(ReportType.PRODUCTOS)).thenReturn(execution);
        when(service.find(any(UUID.class))).thenReturn(execution);

        mockMvc.perform(post("/api/resell-informes/executions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"PRODUCTOS\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("RUNNING"))
                .andExpect(jsonPath("$.stage").value("QUERYING"));
        mockMvc.perform(get("/api/resell-informes/executions/{id}", execution.id()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.percent").value(20));
    }

    @Test
    void rejectsMissingType() throws Exception {
        mockMvc.perform(post("/api/resell-informes/executions").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
