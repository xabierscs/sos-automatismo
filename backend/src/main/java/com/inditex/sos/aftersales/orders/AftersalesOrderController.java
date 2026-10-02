package com.inditex.sos.aftersales.orders;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/aftersales/orders")
public class AftersalesOrderController {
    private final AftersalesOrderService orderService;
    private final ReviveOrderExecutionService reviveService;
    private final RepaymentLinkExecutionService repaymentService;

    public AftersalesOrderController(AftersalesOrderService orderService, ReviveOrderExecutionService reviveService,
            RepaymentLinkExecutionService repaymentService) {
        this.orderService = orderService;
        this.reviveService = reviveService;
        this.repaymentService = repaymentService;
    }

    @PostMapping("/analyze")
    public AnalyzeOrdersResponse analyze(@Valid @RequestBody AnalyzeOrdersRequest request) {
        return orderService.analyze(request.lista_pedidos());
    }

    @PostMapping("/revive-executions")
    public ResponseEntity<ReviveOrderExecutionResponse> revive(@Valid @RequestBody ReviveOrdersRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ReviveOrderExecutionResponse.from(reviveService.start(request.orders())));
    }

    @GetMapping("/revive-executions/{executionId}")
    public ReviveOrderExecutionResponse reviveStatus(@PathVariable UUID executionId) {
        return ReviveOrderExecutionResponse.from(reviveService.find(executionId));
    }

    @PostMapping("/repayment-link-executions")
    public ResponseEntity<RepaymentLinkExecutionResponse> repaymentLinks(
            @Valid @RequestBody CreateRepaymentLinksRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(RepaymentLinkExecutionResponse.from(repaymentService.start(request.orders())));
    }

    @GetMapping("/repayment-link-executions/{executionId}")
    public RepaymentLinkExecutionResponse repaymentLinkStatus(@PathVariable UUID executionId) {
        return RepaymentLinkExecutionResponse.from(repaymentService.find(executionId));
    }
}
