package com.inditex.sos.shared.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PageController.class)
class PageControllerTest {
    @Autowired private MockMvc mockMvc;

    @Test
    void rootRedirectsToHome() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home"));
    }

    @Test
    void homeServesTheFrontend() throws Exception {
        mockMvc.perform(get("/home"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void statusServesTheFrontend() throws Exception {
        mockMvc.perform(get("/status"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void reviveOrderServesTheFrontend() throws Exception {
        mockMvc.perform(get("/revivir-pedido"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void dailyTasksServeTheFrontend() throws Exception {
        mockMvc.perform(get("/tareas-operativas/crear-tareas-diarias"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void cancelDonationsServesTheFrontend() throws Exception {
        mockMvc.perform(get("/tareas-operativas/cancelar-donaciones"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void gridMismatchServesTheFrontend() throws Exception {
        mockMvc.perform(get("/descuadre-grids"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void logsServeTheFrontend() throws Exception {
        mockMvc.perform(get("/system/logs"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void storesMerchantsServesTheFrontend() throws Exception {
        mockMvc.perform(get("/stores-merchants"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void resellReportsServesTheFrontend() throws Exception {
        mockMvc.perform(get("/cuadres/resell-informes"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void postSalesReconciliationServesTheFrontend() throws Exception {
        mockMvc.perform(get("/cuadres/cuadre-postventa"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void cuadreTecOrdersServesTheFrontend() throws Exception {
        mockMvc.perform(get("/cuadres/cuadre-tec-pedidos"))
                .andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }
}
