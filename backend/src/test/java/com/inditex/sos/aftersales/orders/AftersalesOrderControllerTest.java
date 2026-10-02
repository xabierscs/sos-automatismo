package com.inditex.sos.aftersales.orders;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.inditex.sos.shared.web.GlobalExceptionHandler;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {AftersalesOrderController.class, GlobalExceptionHandler.class})
class AftersalesOrderControllerTest {
    @Autowired private MockMvc mockMvc;
    @MockitoBean private AftersalesOrderService orderService;
    @MockitoBean private ReviveOrderExecutionService reviveService;
    @MockitoBean private RepaymentLinkExecutionService repaymentService;

    @Test
    void acceptsListaPedidosContract() throws Exception {
        when(orderService.analyze(anyList())).thenReturn(new AnalyzeOrdersResponse(1, false,
                List.of(OrderAnalysis.error("110000000000360", "not found"))));
        mockMvc.perform(post("/api/aftersales/orders/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lista_pedidos\":[\"110000000000360\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.orders[0].orderId").value("110000000000360"));
    }

    @Test
    void rejectsNonNumericOrders() throws Exception {
        mockMvc.perform(post("/api/aftersales/orders/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lista_pedidos\":[\"invalid\"]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void startsAndReadsReviveExecution() throws Exception {
        ReviveOrderExecution execution = new ReviveOrderExecution(1);
        when(reviveService.start(anyList())).thenReturn(execution);
        when(reviveService.find(execution.id())).thenReturn(execution);

        mockMvc.perform(post("/api/aftersales/orders/revive-executions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orders\":[{\"orderId\":\"110000000000360\",\"storeId\":10701}]}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(execution.id().toString()))
                .andExpect(jsonPath("$.total").value(1));

        mockMvc.perform(get("/api/aftersales/orders/revive-executions/{id}", execution.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void rejectsReviveWithoutStore() throws Exception {
        mockMvc.perform(post("/api/aftersales/orders/revive-executions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orders\":[{\"orderId\":\"110000000000360\"}]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsReviveForNonPrincipalStore() throws Exception {
        mockMvc.perform(post("/api/aftersales/orders/revive-executions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orders\":[{\"orderId\":\"110000000000360\",\"storeId\":10703}]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void startsAndReadsRepaymentLinkExecution() throws Exception {
        RepaymentLinkExecution execution = new RepaymentLinkExecution(1);
        when(repaymentService.start(anyList())).thenReturn(execution);
        when(repaymentService.find(execution.id())).thenReturn(execution);

        mockMvc.perform(post("/api/aftersales/orders/repayment-link-executions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orders\":[{\"order\":\"110000000000360\",\"store\":10703,"
                                + "\"price_data\":{\"value\":2495,\"currency\":\"EUR\",\"exponent\":2}}]}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(execution.id().toString()))
                .andExpect(jsonPath("$.total").value(1));

        mockMvc.perform(get("/api/aftersales/orders/repayment-link-executions/{id}", execution.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void rejectsRepaymentLinkWithoutPriceData() throws Exception {
        mockMvc.perform(post("/api/aftersales/orders/repayment-link-executions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orders\":[{\"order\":\"110000000000360\",\"store\":10703}]}"))
                .andExpect(status().isBadRequest());
    }
}
